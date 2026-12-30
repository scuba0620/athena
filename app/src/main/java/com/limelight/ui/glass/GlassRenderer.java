package com.limelight.ui.glass;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;

import androidx.annotation.RequiresApi;

/**
 * Draws one piece of glass with a shader: a slab with a rounded edge that bends what's behind it.
 *
 * Near the edge, the surface curves down like a lens. Light is bent there by Snell's law, a little
 * more for blue than for red, and the edge catches the light from two sides.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
final class GlassRenderer {
    private static final String SHADER =
            "uniform shader content;" +
            "uniform float2 size;" +
            "uniform float2 origin;" +
            "uniform float radius;" +
            "uniform float bezel;" +
            "uniform float depth;" +
            "uniform float dp;" +
            "uniform float2 light;" +
            "uniform float4 tint;" +
            "uniform float saturation;" +
            "uniform float2 touch;" +
            "uniform float glow;" +

            "float box(float2 p) {" +
            "  float2 q = abs(p) - size * 0.5 + radius;" +
            "  return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - radius;" +
            "}" +

            "float2 bend(float3 normal, float index, float thickness) {" +
            "  float3 ray = refract(float3(0.0, 0.0, -1.0), normal, 1.0 / index);" +
            "  return ray.xy / max(-ray.z, 0.1) * thickness;" +
            "}" +

            "half4 main(float2 coord) {" +
            "  float2 p = coord - origin - size * 0.5;" +
            "  float d = box(p);" +
            "  float mask = clamp(0.5 - d, 0.0, 1.0);" +
            "  if (mask <= 0.0) { return half4(0.0); }" +

            // Which way is out, from the slope of the distance field
            "  float2 g = float2(box(p + float2(1.0, 0.0)) - box(p - float2(1.0, 0.0))," +
            "                    box(p + float2(0.0, 1.0)) - box(p - float2(0.0, 1.0)));" +
            "  g = length(g) > 0.001 ? normalize(g) : float2(0.0);" +

            // The profile of the edge is a squircle, which meets the flat top without a crease
            "  float u = 1.0 - clamp(-d / bezel, 0.0, 1.0);" +
            "  float u4 = u * u * u * u;" +
            "  float height = pow(max(1.0 - u4, 0.0), 0.25);" +
            "  float slope = min(u * u * u / max(pow(max(1.0 - u4, 0.0), 0.75), 0.05), 5.0);" +
            "  float3 normal = normalize(float3(g * slope, 1.0));" +
            "  float thickness = depth + height * bezel;" +

            "  half3 color = half3(content.eval(coord + bend(normal, 1.46, thickness)).r," +
            "                      content.eval(coord + bend(normal, 1.50, thickness)).g," +
            "                      content.eval(coord + bend(normal, 1.55, thickness)).b);" +

            // Glass brings out the colors behind it, then dims them so that text stays readable
            "  half luma = dot(color, half3(0.2126, 0.7152, 0.0722));" +
            "  color = max(mix(half3(luma), color, half(saturation)), half3(0.0));" +
            "  color = mix(color, half3(tint.rgb), half(tint.a));" +

            // Steep parts reflect more
            "  float fresnel = pow(1.0 - normal.z, 3.0);" +
            "  float facing = dot(g, light);" +
            "  float glint = pow(max(facing, 0.0), 2.5) + 0.65 * pow(max(-facing, 0.0), 2.5);" +
            "  float rim = 1.0 - smoothstep(0.0, 1.4 * dp, -d);" +
            "  float sheen = exp(d / (5.0 * dp));" +
            "  float shine = rim * (0.10 + 0.80 * glint) + sheen * (0.03 + 0.20 * glint) + fresnel * 0.10;" +
            "  shine += (1.0 - smoothstep(0.0, size.y, p.y + size.y * 0.5)) * 0.035;" +

            // A finger lights the glass up from inside
            "  float2 t = (coord - origin - touch) / (90.0 * dp);" +
            "  shine += glow * (0.05 + 0.22 * exp(-dot(t, t)));" +

            "  color = min(color + half3(shine), half3(1.0));" +
            "  return half4(color, 1.0) * half(mask);" +
            "}";

    private final RuntimeShader shader = compile();
    private final Paint paint = new Paint();
    private final Matrix matrix = new Matrix();
    private RenderNode node;

    private static RuntimeShader compile() {
        try {
            return new RuntimeShader(SHADER);
        } catch (IllegalArgumentException e) {
            // Early versions of the language had another name for this
            return new RuntimeShader(SHADER.replace("content.eval(", "sample(content, "));
        }
    }

    void setShape(float width, float height, float radius, GlassStyle style, float dp) {
        // Thin pieces have a thinner edge, so that there's always a flat part in the middle
        float bezel = Math.min(style.bezelDp * dp, Math.min(width, height) * 0.42f);
        shader.setFloatUniform("size", width, height);
        shader.setFloatUniform("radius", radius);
        shader.setFloatUniform("bezel", bezel);
        shader.setFloatUniform("depth", style.depthDp * dp);
        shader.setFloatUniform("dp", dp);
        shader.setFloatUniform("tint", style.red, style.green, style.blue, style.tint);
        shader.setFloatUniform("saturation", style.saturation);
    }

    void setLighting(float lightX, float lightY, float touchX, float touchY, float glow) {
        shader.setFloatUniform("light", lightX, lightY);
        shader.setFloatUniform("touch", touchX, touchY);
        shader.setFloatUniform("glow", glow);
    }

    /** @return false if there is no backdrop yet */
    boolean drawOver(Canvas canvas, View view, GlassBackdrop backdrop, float width, float height) {
        backdrop.getBlurredToView(view, matrix);
        Bitmap bitmap = backdrop.getBlurred();
        if (bitmap == null) {
            return false;
        }

        BitmapShader input = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        input.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
        input.setLocalMatrix(matrix);
        shader.setInputShader("content", input);
        shader.setFloatUniform("origin", 0, 0);
        paint.setShader(shader);
        canvas.drawRect(0, 0, width, height, paint);
        return true;
    }

    /** For glass that floats above things that move: bends a live copy of another view. */
    void drawOverView(Canvas canvas, View view, GlassBackdrop backdrop, View source,
                      float width, float height, GlassStyle style, float dp) {
        // The edge bends in light from a little outside of the glass
        int margin = (int) (40 * dp);
        if (node == null) {
            node = new RenderNode("glass");
        }
        node.setPosition(-margin, -margin, (int) width + margin, (int) height + margin);

        int[] here = new int[2], there = new int[2];
        view.getLocationInWindow(here);
        source.getLocationInWindow(there);
        RecordingCanvas recording = node.beginRecording();
        try {
            recording.translate(margin, margin);
            backdrop.drawBehind(view, recording);
            recording.translate(there[0] - here[0], there[1] - here[1]);
            source.draw(recording);
        } finally {
            node.endRecording();
        }

        shader.setFloatUniform("origin", margin, margin);
        RenderEffect blur = RenderEffect.createBlurEffect(style.blurDp * dp, style.blurDp * dp, Shader.TileMode.CLAMP);
        node.setRenderEffect(RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(shader, "content"), blur));
        canvas.drawRenderNode(node);
    }
}
