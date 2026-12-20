/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.plugin.testing;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import org.apache.maven.artifact.Artifact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ArtifactStubFactoryTest {
    @Test
    public void testVersionChecks() throws IOException {
        ArtifactStubFactory factory = new ArtifactStubFactory();
        assertTrue(factory.getReleaseArtifact().isRelease());
        assertFalse(factory.getReleaseArtifact().isSnapshot());
        assertTrue(factory.getSnapshotArtifact().isSnapshot());
        assertFalse(factory.getSnapshotArtifact().isRelease());
    }

    @Test
    public void testCreateFiles() throws IOException {
        ArtifactStubFactory factory = new ArtifactStubFactory();
        assertFalse(factory.isCreateFiles());
    }

    @Test
    public void testFormattedFileNameWithClassifier() throws IOException {
        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0", Artifact.SCOPE_COMPILE, "jar", "sources");
        assertEquals("a-1.0-sources.jar", ArtifactStubFactory.getFormattedFileName(artifact, false));
        assertEquals("a-sources.jar", ArtifactStubFactory.getFormattedFileName(artifact, true));
    }

    @Test
    public void testFormattedFileNameWithoutClassifier() throws IOException {
        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        assertEquals("a-1.0.jar", ArtifactStubFactory.getFormattedFileName(artifact, false));
        assertEquals("a.jar", ArtifactStubFactory.getFormattedFileName(artifact, true));
    }

    @Test
    public void testSetArtifactFileCopiesSourceFile(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src.txt");
        Files.write(src, "content".getBytes(StandardCharsets.UTF_8));
        Path workingDir = tempDir.resolve("work");

        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        factory.setArtifactFile(artifact, workingDir.toFile(), src.toFile());

        File file = artifact.getFile();
        assertEquals(workingDir.resolve("a-1.0.jar").toFile(), file);
        assertEquals("content", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void testSetArtifactFileKeepsTheSourceTimestamp(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src.txt");
        Files.write(src, "content".getBytes(StandardCharsets.UTF_8));
        FileTime lastModified = FileTime.fromMillis(1_000_000_000_000L);
        Files.setLastModifiedTime(src, lastModified);

        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        factory.setArtifactFile(artifact, tempDir.resolve("work").toFile(), src.toFile());

        assertEquals(lastModified, Files.getLastModifiedTime(artifact.getFile().toPath()));
    }

    @Test
    public void testSetArtifactFileOverwritesExistingFile(@TempDir Path tempDir) throws IOException {
        Path src = tempDir.resolve("src.txt");
        Files.write(src, "new".getBytes(StandardCharsets.UTF_8));
        Path workingDir = tempDir.resolve("work");
        Files.createDirectories(workingDir);
        Files.write(workingDir.resolve("a-1.0.jar"), "old content".getBytes(StandardCharsets.UTF_8));

        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        factory.setArtifactFile(artifact, workingDir.toFile(), src.toFile());

        assertEquals("new", new String(Files.readAllBytes(artifact.getFile().toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void testSetArtifactFileFromItself(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("a-1.0.jar");
        Files.write(file, "same".getBytes(StandardCharsets.UTF_8));

        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        factory.setArtifactFile(artifact, tempDir.toFile(), file.toFile());

        assertEquals("same", new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
    }

    @Test
    public void testSetArtifactFileRejectsDirectory(@TempDir Path tempDir) throws IOException {
        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        Path source = Files.createDirectory(tempDir.resolve("source"));
        Path destination = tempDir.resolve("a-1.0.jar");
        Files.write(destination, "original".getBytes(StandardCharsets.UTF_8));

        assertThrows(IOException.class, () -> factory.setArtifactFile(artifact, tempDir.toFile(), source.toFile()));
        assertEquals("original", new String(Files.readAllBytes(destination), StandardCharsets.UTF_8));
    }

    @Test
    public void testSetArtifactFileMissingSource(@TempDir Path tempDir) throws IOException {
        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        File missing = tempDir.resolve("missing.txt").toFile();
        IOException e =
                assertThrows(IOException.class, () -> factory.setArtifactFile(artifact, tempDir.toFile(), missing));
        assertEquals("No such file: " + missing, e.getMessage());
    }

    @Test
    public void testSetArtifactFileCreatesEmptyFile(@TempDir Path tempDir) throws IOException {
        ArtifactStubFactory factory = new ArtifactStubFactory();
        Artifact artifact = factory.createArtifact("g", "a", "1.0");
        factory.setArtifactFile(artifact, tempDir.resolve("deep").toFile());
        assertTrue(Files.isRegularFile(artifact.getFile().toPath()));
        assertEquals(0, artifact.getFile().length());
    }

    static class Base {
        private String baseField = "base";

        String baseValue() {
            return baseField;
        }
    }

    static class Derived extends Base {
        private String derivedField = "derived";

        String derivedValue() {
            return derivedField;
        }
    }

    @Test
    public void testSetVariableValueToObjectFindsFieldInHierarchy() throws IllegalAccessException {
        Derived derived = new Derived();
        ArtifactStubFactory.setVariableValueToObject(derived, "derivedField", "d2");
        ArtifactStubFactory.setVariableValueToObject(derived, "baseField", "b2");
        assertEquals("d2", derived.derivedValue());
        assertEquals("b2", derived.baseValue());
    }

    @Test
    public void testSetVariableValueToObjectUnknownField() {
        Derived derived = new Derived();
        assertThrows(
                NullPointerException.class, () -> ArtifactStubFactory.setVariableValueToObject(derived, "nope", "x"));
    }
}
