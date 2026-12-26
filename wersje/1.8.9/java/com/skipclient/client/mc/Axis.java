package com.skipclient.client.mc;

import org.joml.Quaternionf;

public enum Axis {
    XP, YP, ZP;

    public Quaternionf rotation(float radians) {
        return switch (this) {
            case XP -> new Quaternionf().rotationX(radians);
            case YP -> new Quaternionf().rotationY(radians);
            case ZP -> new Quaternionf().rotationZ(radians);
        };
    }

    public Quaternionf rotationDegrees(float degrees) { return rotation((float) Math.toRadians(degrees)); }
}
