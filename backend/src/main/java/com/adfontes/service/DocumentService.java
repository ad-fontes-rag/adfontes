package com.adfontes.service;

import com.adfontes.dto.DocumentSummary;
import com.adfontes.dto.UploadDocumentRequest;
import com.adfontes.dto.UploadVersionRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;

public abstract class DocumentService {
  public abstract DocumentSummary upload(UploadDocumentRequest request);

  public abstract DocumentSummary uploadVersion(UploadVersionRequest request);

  public abstract DocumentSummary getDocument(UUID documentId);

  public abstract List<DocumentSummary> listDocuments();

  public abstract Resource download(UUID documentId, UUID versionId);
}
