package com.taskmailassist.model;

import java.util.List;
import java.util.Map;

public record ImportOptions(
        int headerRow,
        int sheetIndex,
        Map<String, String> mapping,
        String mode,
        List<String> keyColumnIds,
        boolean overwriteBlank,
        boolean continueOnError) { }
