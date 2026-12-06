package com.sics.core.stadium;

/** Camera interaction states: Overview -> Block Selection -> Video Fly-to-Row -> First-Person Sightline. */
public enum CameraMode {
    OVERVIEW,
    FLY_TO_BLOCK,
    BLOCK_SELECT,
    FLY_TO_ROW,
    TURN_TO_PITCH,
    SEAT_FIRST_PERSON,
    FLY_TO_OVERVIEW
}
