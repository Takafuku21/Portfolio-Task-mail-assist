package com.taskmailassist.model;

import java.time.LocalDate;

public record WorkspaceRecord(String id, String name, String kind, LocalDate referenceDate) {
}
