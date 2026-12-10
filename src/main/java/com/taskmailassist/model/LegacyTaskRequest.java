package com.taskmailassist.model;

import java.util.Map;

public record LegacyTaskRequest(String id, Map<String, Object> values) {
}
