package com.adfontes.service;

import com.adfontes.dto.DocumentSummary;
import com.adfontes.dto.UploadDocumentRequest;
import com.adfontes.dto.UploadVersionRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class DocumentService {
  public DocumentSummary upload(UploadDocumentRequest request) {
    return null;
  }

  public DocumentSummary uploadVersion(UploadVersionRequest request) {
    return null;
  }

  public DocumentSummary getDocument(UUID documentId) {
    return null;
  }

  public List<DocumentSummary> listDocuments() {
    return null;
  }

  public Resource download(UUID documentId, UUID versionId) {
    return null;
  }
}
