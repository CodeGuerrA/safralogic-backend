package com.safralogic.backend.modules.storage.domain.port;

import java.io.InputStream;

public interface StorageReadPort {

    InputStream getObject(String objectKey);
}
