package com.adfontes.dto;

import org.springframework.web.multipart.MultipartFile;

public record UploadDocumentRequest(MultipartFile file) {}
