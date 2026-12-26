package com.skipclient.client.mc;

/** Widok pod F5, w tej samej kolejnosci co w grze. */
public enum CameraType {
    FIRST_PERSON, THIRD_PERSON_BACK, THIRD_PERSON_FRONT;

    public boolean isFirstPerson() { return this == FIRST_PERSON; }
}
