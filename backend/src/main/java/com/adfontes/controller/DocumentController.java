package com.adfontes.controller;

import com.adfontes.dto.DocumentSummary;
import com.adfontes.dto.UploadDocumentRequest;
import com.adfontes.dto.UploadVersionRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

public abstract class DocumentController {
  public abstract ResponseEntity<DocumentSummary> upload(UploadDocumentRequest request);

  public abstract ResponseEntity<DocumentSummary> uploadVersion(UploadVersionRequest request);

  public abstract ResponseEntity<DocumentSummary> getDocument(UUID documentId);

  public abstract ResponseEntity<List<DocumentSummary>> listDocuments();

  public abstract ResponseEntity<Resource> download(UUID documentId, UUID versionId);
}
