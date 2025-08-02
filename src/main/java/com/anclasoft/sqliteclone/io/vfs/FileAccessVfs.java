package com.anclasoft.sqliteclone.io.vfs;

import java.io.IOException;
import java.nio.ByteBuffer;

public interface FileAccessVfs extends AutoCloseable {
    void open() throws IOException;

    int read(ByteBuffer buffer, long position) throws IOException;

    int write(ByteBuffer buffer, long position) throws IOException;

    long size();

    void truncate(long size);

    @Override void close() throws IOException;

}
