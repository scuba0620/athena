package com.limelight;

import android.graphics.RuntimeShader;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class ShaderProbeTest {
    @Test
    public void probe() {
        String[] sources = {
                "uniform shader content; half4 main(float2 c) { return content.eval(c); }",
                "uniform shader content; half4 main(float2 c) { return half4(content.eval(c).r); }",
                "uniform shader content; uniform float2 size; half4 main(float2 c) { return content.eval(c + size); }",
                "uniform shader content; float2 f(float2 a) { return a; } half4 main(float2 c) { return content.eval(c + f(c)); }",
                "uniform shader img; half4 main(float2 c) { return half4(img.eval(c).r); }",
                "uniform shader content;\nhalf4 main(float2 c) {\n  half3 x = half3(content.eval(c).r, content.eval(c).g, content.eval(c).b);\n return half4(x, 1.0); }",
        };
        for (int i = 0; i < sources.length; i++) {
            String result = "ok";
            try {
                new RuntimeShader(sources[i]);
            } catch (Throwable t) {
                result = String.valueOf(t.getMessage()).replace('\n', ' ');
            }
            System.err.println("PROBE " + i + " " + result);
        }
        for (int sdk = 0; sdk < 1; sdk++) {
            System.err.println("PROBE sdk " + android.os.Build.VERSION.SDK_INT);
        }
    }
}
