package com.accessable.core;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SurveyTargetTest { @Test void acceptsOneTarget() { assertDoesNotThrow(() -> new SurveyTarget(null, null, 7L)); } @Test void rejectsZeroOrManyTargets() { assertThrows(IllegalArgumentException.class, () -> new SurveyTarget(null, null, null)); assertThrows(IllegalArgumentException.class, () -> new SurveyTarget(1L, 2L, null)); } }
