package com.adfontes.dto;

import java.util.UUID;

public record DocumentSummary(
    UUID documentId, UUID versionId, int versionNumber, String originalFilename) {}
