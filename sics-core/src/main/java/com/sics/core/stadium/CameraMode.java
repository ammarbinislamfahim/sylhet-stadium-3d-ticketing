package com.sics.core.stadium;

/** Where the camera is: outside the ground, in front of a block, in a seat, or on the way to one of them. */
public enum CameraMode {
    OVERVIEW,
    FLY_TO_BLOCK,
    BLOCK_SELECT,
    FLY_TO_SEAT,
    SEAT_FIRST_PERSON,
    FLY_TO_OVERVIEW
}
