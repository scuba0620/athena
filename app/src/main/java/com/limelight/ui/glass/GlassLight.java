package com.limelight.ui.glass;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The light that glints on the edges of the glass. It stays put in the room, so the glints wander
 * as the device is tilted. The sensor only runs while glass is on screen.
 */
final class GlassLight implements SensorEventListener {
    static final GlassLight INSTANCE = new GlassLight();

    private static final float REST_X = -0.55f, REST_Y = -0.835f;

    private final Set<GlassDrawable> users = Collections.newSetFromMap(new WeakHashMap<>());
    private SensorManager sensors;
    private boolean running;
    private float tiltX, tiltY;
    private float x = REST_X, y = REST_Y;

    private GlassLight() {}

    float getX() {
        return x;
    }

    float getY() {
        return y;
    }

    void add(Context context, GlassDrawable user) {
        users.add(user);
        if (!running) {
            sensors = (SensorManager) context.getApplicationContext().getSystemService(Context.SENSOR_SERVICE);
            Sensor gravity = sensors != null ? sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) : null;
            running = gravity != null && sensors.registerListener(this, gravity, SensorManager.SENSOR_DELAY_UI);
        }
    }

    void remove(GlassDrawable user) {
        users.remove(user);
        if (users.isEmpty() && running) {
            sensors.unregisterListener(this);
            running = false;
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        // Smoothed, because hands are never still
        tiltX += (event.values[0] / 9.81f - tiltX) * 0.12f;
        tiltY += (event.values[1] / 9.81f - tiltY) * 0.12f;

        double angle = Math.atan2(REST_Y, REST_X) + (tiltX - tiltY * 0.5f) * 1.1f;
        float newX = (float) Math.cos(angle), newY = (float) Math.sin(angle);
        if (Math.abs(newX - x) + Math.abs(newY - y) > 0.03f) {
            x = newX;
            y = newY;
            for (GlassDrawable user : users) {
                user.invalidateSelf();
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}
