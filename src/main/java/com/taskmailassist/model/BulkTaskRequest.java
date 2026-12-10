package com.taskmailassist.model;

import java.util.List;

public record BulkTaskRequest(List<String> ids, String statusColumnId, String status) { }
