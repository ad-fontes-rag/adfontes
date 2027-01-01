package com.adfontes.repository;

import com.adfontes.model.Document;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public abstract class DocumentRepository {
  public abstract Optional<Document> findById(UUID documentId);

  public abstract List<Document> findAll();

  public abstract void save(Document document);
}
