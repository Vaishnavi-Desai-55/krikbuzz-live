package com.krikbuzz.live.entity;

public enum DeliveryType {
    NORMAL, WIDE, NO_BALL, LEG_BYE;

    public boolean isLegal() {
        return this == NORMAL || this == LEG_BYE;
    }
}
