package com.anclasoft.sqliteclone.io.vfs;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DiskFileVfsTest {
    private Path mockPath;
    private DiskFileVfs diskFileVfs;

    @Mock
    FileChannel mockChannel;

    @BeforeEach
    void setUp(@TempDir Path tempDir) throws IOException {
        mockPath = tempDir.resolve("testfile.bin");
        Files.write(mockPath, new byte[]{0x01, 0x02, 0x03, 0x04, 0x05});
        diskFileVfs = new DiskFileVfs(mockPath);
        diskFileVfs.open();
    }

    @AfterEach
    void tearDown() throws IOException {
        if (diskFileVfs != null) {
            diskFileVfs.close();
        }
    }

    @Test
    @DisplayName("open() should successfully open channel with correct options")
    void openShouldSuccessfullyOpenChannel() throws Exception {
        try (MockedStatic<FileChannel> fileChannelMock = mockStatic(FileChannel.class)) {
            fileChannelMock.when(() -> FileChannel.open(
                            eq(mockPath),
                            eq(StandardOpenOption.CREATE),
                            eq(StandardOpenOption.READ),
                            eq(StandardOpenOption.WRITE)))
                    .thenReturn(mockChannel);

            diskFileVfs.open();

            fileChannelMock.verify(() -> FileChannel.open(
                    mockPath,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.READ,
                    StandardOpenOption.WRITE));
        }
    }

    @Test
    @DisplayName("open() should close existing channel before opening new one")
    void openShouldCloseExistingChannel() throws Exception {
        try (MockedStatic<FileChannel> fileChannelMock = mockStatic(FileChannel.class)) {
            fileChannelMock.when(() -> FileChannel.open(
                            any(Path.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class)
                    ))
                    .thenReturn(mockChannel);

            diskFileVfs.open();

            doNothing().when(mockChannel).close();

            diskFileVfs.open();

            verify(mockChannel, times(1)).close();
        }
    }

    @Test
    @DisplayName("open() should throw IOException when channel opening fails")
    void openShouldThrowWhenChannelOpeningFails() throws Exception {
        try (MockedStatic<FileChannel> fileChannelMock = mockStatic(FileChannel.class)) {
            fileChannelMock.when(() -> FileChannel.open(
                            any(Path.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class)
                    ))
                    .thenThrow(new IOException("Test error"));

            assertThrows(IOException.class, () -> diskFileVfs.open());
        }
    }

    @Test
    @DisplayName("open() should handle null fileChannel gracefully")
    void openShouldHandleNullFileChannel() throws Exception {
        try (MockedStatic<FileChannel> fileChannelMock = mockStatic(FileChannel.class)) {
            // Set fileChannel to null via reflection
            Field field = DiskFileVfs.class.getDeclaredField("fileChannel");
            field.setAccessible(true);
            field.set(diskFileVfs, null);

            fileChannelMock.when(() -> FileChannel.open(
                            any(Path.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class)
                    ))
                    .thenReturn(mockChannel);

            assertDoesNotThrow(() -> diskFileVfs.open());
        }
    }

    @Test
    @DisplayName("open() should propagate IOExceptions")
    void openShouldPropagateIoExceptions() throws Exception {
        try (MockedStatic<FileChannel> fileChannelMock = mockStatic(FileChannel.class)) {
            fileChannelMock.when(() -> FileChannel.open(
                            any(Path.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class),
                            any(StandardOpenOption.class)
                    ))
                    .thenThrow(new IOException("Test error"));

            IOException exception = assertThrows(IOException.class, () -> diskFileVfs.open());
            assertEquals("Error on opening file", exception.getMessage());
            assertNotNull(exception.getCause());
        }
    }

    private FileChannel getInternalFileChannel(DiskFileVfs vfs) throws Exception {
        Field field = DiskFileVfs.class.getDeclaredField("fileChannel");
        field.setAccessible(true);
        return (FileChannel) field.get(vfs);
    }

    @Test
    @DisplayName("Should successfully read data from specified position")
    void readShouldReadDataFromCorrectPosition() throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(2);
        int bytesRead = diskFileVfs.read(buffer, 1);

        assertEquals(2, bytesRead);
        buffer.flip();
        assertEquals(0x02, buffer.get());
        assertEquals(0x03, buffer.get());
    }

    @Test
    @DisplayName("Should handle empty buffer by returning zero bytes read")
    void readShouldHandleEmptyBuffer() throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(0);
        int bytesRead = diskFileVfs.read(buffer, 0);

        assertEquals(0, bytesRead);
    }

    @Test
    @DisplayName("Should return -1 when reading at end of file")
    void readShouldReturnMinusOneAtEndOfFile() throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(10);
        int bytesRead = diskFileVfs.read(buffer, Files.size(mockPath));

        assertEquals(-1, bytesRead);
    }

    @Test
    @DisplayName("Should handle position beyond file size")
    void readShouldHandlePositionBeyondFileSize() throws IOException {
        ByteBuffer buffer = ByteBuffer.allocate(10);
        int bytesRead = diskFileVfs.read(buffer, Files.size(mockPath) + 100);

        assertEquals(-1, bytesRead);
    }

    @Test
    @DisplayName("Should throw IOException when channel is not open")
    void readShouldThrowIOExceptionWhenChannelNotOpen() throws IOException {
        diskFileVfs.close();
        ByteBuffer buffer = ByteBuffer.allocate(1);

        IOException exception = assertThrows(IOException.class,
                () -> diskFileVfs.read(buffer, 0));

        assertEquals("Error writing on file", exception.getMessage());
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when position is negative")
    void readShouldThrowNonReadableChannelExceptionForNegativePosition() {
        ByteBuffer buffer = ByteBuffer.allocate(1);

        assertThrows(IllegalArgumentException.class, () -> diskFileVfs.read(buffer, -1));
    }

    @Test
    @DisplayName("Should throw NullPointerException when buffer is null")
    void readShouldThrowNullPointerExceptionForNullBuffer() {
        assertThrows(NullPointerException.class, () -> diskFileVfs.read(null, 0));
    }
}