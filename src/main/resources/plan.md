# Project: SQLite Java Clone
This document outlines the comprehensive plan for building a clone of the SQLite database engine in Java. The project will follow a layered architectural approach, ensuring a clear separation of concerns from low-level file I/O to the high-level SQL interface.

Phase 1: File System and Paging (io package)
Goal: Establish the foundation for all file interaction. This phase abstracts raw bytes into a logical structure of fixed-size pages, mirroring SQLite's on-disk format.

## 1.1. Virtual File System (VFS, JavaVFS)
Context: The VFS layer is the bedrock of our database. It provides an abstraction over the underlying file system, allowing the rest of our code to remain independent of how file operations are performed. Our JavaVFS class will be a concrete implementation of this abstraction, using java.nio for efficient, random-access file I/O. This is where we will handle the nitty-gritty details of reading and writing raw bytes at specific offsets.

Checklist:

[ ] Create VFS interface: Define a clear contract for file manipulation with methods like read, write, close, getFileSize, and truncate.

[ ] Create JavaVFS class: Implement the VFS interface.

[ ] Constructor: Open or create a file based on a given path. Use StandardOpenOption to specify file access modes (e.g., read/write, create if not exists).

[ ] read(ByteBuffer buffer, long offset): Read bytes from the file starting at a specified offset into the provided ByteBuffer. The number of bytes to read is determined by the buffer's capacity or limit.

[ ] write(ByteBuffer buffer, long offset): Write bytes from a ByteBuffer to the file, starting at a specific offset. This is for modifying existing data, not appending.

[ ] getFileSize(): Return the total size of the file in bytes.

[ ] truncate(long size): Change the file's size to size. This can either shrink or grow the file.

[ ] close(): Close the underlying FileChannel to release system resources.

## 1.2. Page Manager (Pager)
Context: The Pager is the crucial link between the byte-oriented VFS and the page-oriented data structures. It translates 1-based page numbers into byte offsets, effectively partitioning the single database file into a series of logical pages. In a full-featured database, this layer would also handle caching, concurrency, and journaling. For our initial implementation, we'll focus on the core read/write functionality.

Why Pages? A fixed-size page is the unit of disk access. By reading and writing in page-sized chunks, we can optimize I/O operations and manage data more efficiently.

Checklist:

[ ] Create Pager class: The class will hold a VFS instance and the pageSize.

[ ] Constructor: Initialize with a VFS implementation and a pageSize.

[ ] readPage(long pageNumber): Read a single page of data. The method must calculate the correct file offset using the formula: offset = (pageNumber - 1) * pageSize.

[ ] writePage(long pageNumber, ByteBuffer buffer): Write the contents of a ByteBuffer (representing a page) to the file at the correct offset.

[ ] allocateNewPage(): Append a new, empty page to the end of the file by calling vfs.write() at the current file size. Return the new page number.

[ ] getNumberOfPages(): Calculate the total number of pages in the file by dividing vfs.getFileSize() by the pageSize.

[ ] close(): Close the underlying VFS instance.

## Phase 2: Database Storage (storage package)
Goal: Implement the core data structures that define the database's on-disk format, from the file header to the B-tree.

## 2.1. Database Header (DatabaseHeader)
Context: The first 100 bytes of every SQLite database file are a header containing essential metadata. Without correctly parsing this header, we cannot interpret the rest of the file. All multi-byte values in the header are stored in big-endian format.

Key Fields & Their Purpose:

Offset 0, Size 16: Magic String ("SQLite format 3\0"): A constant signature to verify that the file is a valid SQLite version 3 database.

Offset 16, Size 2: Page Size: The size of each page in the database file. This value is critical for the Pager and is a power of two between 512 and 65536.

Offset 40, Size 4: Schema Cookie: A counter that increments with every change to the database schema. It's used by clients to quickly check if a cached schema is still valid, improving performance.

Checklist:

[ ] Create DatabaseHeader class: A class with fields corresponding to the key header properties.

[ ] read(ByteBuffer buffer): A method to parse the 100-byte header from a ByteBuffer and populate the fields. Crucially, set the ByteBuffer's byte order to BIG_ENDIAN before reading.

[ ] write(ByteBuffer buffer): A method to serialize the header's fields back into a ByteBuffer.

[ ] createDefault(int pageSize): A static factory method to generate a new, valid header for a brand new database file.

## 2.2. B-Tree (BTree)
Context: The B-tree is the central data structure for all table and index data. It's a self-balancing tree optimized for disk access, where each node of the tree is a single page in the database file. This design minimizes disk I/O, as data access requires traversing only a few pages.

Node Types: There are two main types of B-tree pages: Internal Pages (which hold pointers to other pages) and Leaf Pages (which hold the actual row data). Our B-tree implementation will use page numbers to reference other nodes, making it persistent.

Checklist:

[ ] Create BTree class: The B-tree's logic will be backed by a Pager instance to read and write its nodes (pages).

[ ] Constructor: Initialize with a Pager instance and the page number of the B-tree's root.

[ ] Node Abstraction: Design a mechanism (e.g., classes or records) to represent B-tree nodes in memory. These objects must be able to be serialized/deserialized from a ByteBuffer and use page numbers as pointers to children.

[ ] get(byte[] key): Traverse the B-tree from the root to a leaf page to find and retrieve the value associated with a given key.

[ ] insert(byte[] key, byte[] value): Insert a new key-value pair. This logic must handle the potential for node splits, which involves allocating new pages via the Pager and updating parent pointers.

[ ] delete(byte[] key): (Optional for initial version) Remove a key-value pair, handling node merges and rebalancing.

## Phase 3: SQL Engine and VM (sql package)
Goal: Build the components that allow users to interact with our database using the SQL language. This is the final, most complex layer.

## 3.1. Tokenizer/Lexer
Context: The first step in processing an SQL query is to break it down into a stream of fundamental building blocks called "tokens." For example, the query SELECT id FROM users; would be tokenized into [KEYWORD_SELECT, IDENTIFIER_id, KEYWORD_FROM, IDENTIFIER_users, SEMICOLON].

Checklist:

[ ] Create Tokenizer class: A class that iterates through an SQL string and produces a list or stream of Token objects.

## 3.2. Parser
Context: The parser takes the linear stream of tokens and builds a hierarchical data structure called an Abstract Syntax Tree (AST). The AST represents the query's logical structure, which is much easier for a program to understand than the raw token stream.

Checklist:

[ ] Create Parser class: A class that takes the token stream from the tokenizer and builds a structured AST.

## 3.3. Virtual Machine (VirtualMachine)
Context: The Virtual Machine is the core interpreter that executes the AST. It translates the high-level query operations into a sequence of low-level instructions (like "read a page," "seek to a key," "write a row") that interact directly with our BTree layer.

Checklist:

[ ] Create VirtualMachine class: Implement a simple instruction set and an execution loop to process the AST.

## 3.4. Database (Database)
Context: This will be the main entry point for a user or application. It acts as a facade, hiding the complexity of the internal layers. A user will only need to call a single method, execute(String sql), and the Database class will orchestrate the entire process.

Checklist:

[ ] Create Database class: A public-facing class with a method execute(String sql) that orchestrates the Tokenizer, Parser, VirtualMachine, and BTree.

[ ] Example Usage: The Main.java class will use this Database facade to demonstrate the full functionality.