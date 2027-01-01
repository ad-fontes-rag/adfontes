package com.adfontes.repository;

import com.adfontes.model.Document;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DocumentRepository extends JpaRepository<Document, UUID> {
  @Override
  @EntityGraph(attributePaths = "versions")
  Optional<Document> findById(UUID id);

  @Override
  @EntityGraph(attributePaths = "versions")
  List<Document> findAll();
}
