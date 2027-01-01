package com.adfontes.controller;

import com.adfontes.exception.DocumentNotFoundException;
import com.adfontes.exception.DuplicateDocumentException;
import com.adfontes.exception.InvalidDocumentException;
import org.springframework.http.ProblemDetail;

public abstract class DocumentExceptionHandler {
  public abstract ProblemDetail handleDuplicate(DuplicateDocumentException exception);

  public abstract ProblemDetail handleNotFound(DocumentNotFoundException exception);

  public abstract ProblemDetail handleInvalid(InvalidDocumentException exception);
}
