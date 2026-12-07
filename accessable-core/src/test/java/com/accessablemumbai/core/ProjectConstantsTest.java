package com.accessablemumbai.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectConstantsTest {
    @Test
    void pilotReferencePointIsTheAgreedLocation() {
        assertEquals("AccessAble Mumbai", ProjectConstants.PROJECT_NAME);
        assertEquals(19.2059442, ProjectConstants.PILOT_LATITUDE);
        assertEquals(72.8745916, ProjectConstants.PILOT_LONGITUDE);
    }
}
