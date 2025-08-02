package com.anclasoft.sqliteclone.io.vfs;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public class DiskFileVfs implements FileAccessVfs {
    private FileChannel fileChannel;
    private final Path path;

    public DiskFileVfs(Path path) {
        this.path = path;
    }

    @Override
    public void open() throws IOException {
        try {
            close();
            fileChannel = FileChannel.open(path, StandardOpenOption.CREATE,
                    StandardOpenOption.READ,
                    StandardOpenOption.WRITE);
        } catch (IOException exception) {
            System.getLogger(DiskFileVfs.class.getName())
                    .log(System.Logger.Level.ERROR, "Error on opening the specified path %s".formatted(path.getFileName()), exception);
            throw new IOException("Error on opening file", exception);
        }
    }

    @Override
    public int read(ByteBuffer buffer, long position) throws IOException {
        try {
            return fileChannel.read(buffer, position);
        } catch (IOException e) {
            throw new IOException("Error writing on file", e);
        }
    }

    @Override
    public int write(ByteBuffer buffer, long position) throws IOException {
        return fileChannel.write(buffer, position);
    }

    @Override
    public long size() {
        return 0;
    }

    @Override
    public void truncate(long size) {

    }

    @Override
    public void close() throws IOException {
        if (fileChannel != null) {
            Path file = path.getFileName();
            try {
                System.getLogger(DiskFileVfs.class.getName())
                        .log(System.Logger.Level.INFO, "File already opened, now closing, file: %s".formatted(file));
                fileChannel.close();
            }
            catch (IOException ex) {
                System.getLogger(DiskFileVfs.class.getName())
                        .log(System.Logger.Level.ERROR, "Error closing file %s".formatted(file), ex);
            }
        }
    }
}
