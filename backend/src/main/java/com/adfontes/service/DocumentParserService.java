package com.adfontes.service;

import com.adfontes.model.Page;
import java.io.IOException;
import java.util.List;
import org.springframework.core.io.Resource;

public abstract class DocumentParserService {
  public abstract List<Page> parse(Resource content) throws IOException;
}
