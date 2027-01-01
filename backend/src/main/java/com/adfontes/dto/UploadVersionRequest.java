package com.adfontes.dto;

import java.util.UUID;
import org.springframework.web.multipart.MultipartFile;

public record UploadVersionRequest(UUID documentId, MultipartFile file) {}
