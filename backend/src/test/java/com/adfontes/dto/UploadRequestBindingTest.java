package com.adfontes.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import org.springframework.web.bind.ServletRequestDataBinder;

class UploadRequestBindingTest {
  private final MockMultipartFile file = new MockMultipartFile("file", new byte[] {1});

  @Test
  void bindsFileForNewDocument() {
    var request = new MockMultipartHttpServletRequest();
    request.addFile(file);

    assertThat(bind(request, UploadDocumentRequest.class).file()).isSameAs(file);
  }

  @Test
  void bindsDocumentIdAndFileForNewVersion() {
    var id = UUID.randomUUID();
    var request = new MockMultipartHttpServletRequest();
    request.addParameter("documentId", id.toString());
    request.addFile(file);

    var version = bind(request, UploadVersionRequest.class);
    assertThat(version.documentId()).isEqualTo(id);
    assertThat(version.file()).isSameAs(file);
  }

  private static <T> T bind(MockMultipartHttpServletRequest request, Class<T> type) {
    var binder = new ServletRequestDataBinder(null);
    binder.setTargetType(ResolvableType.forClass(type));
    binder.construct(request);
    assertThat(binder.getBindingResult().getAllErrors()).isEmpty();
    return type.cast(binder.getTarget());
  }
}
