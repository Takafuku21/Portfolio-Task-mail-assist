package com.taskmailassist.model;

import java.util.Map;

public record TaskResponse(String id, Map<String, Object> values) {
}
