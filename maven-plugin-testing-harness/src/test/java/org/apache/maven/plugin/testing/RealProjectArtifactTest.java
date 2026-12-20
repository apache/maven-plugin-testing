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

import org.apache.maven.api.di.Provides;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The example in {@code src/site/markdown/examples/artifact.md}: a real {@link MavenProject} with a real
 * {@link DefaultArtifact} and {@link DefaultArtifactHandler}, supplied through {@link Provides}.
 */
@MojoTest
class RealProjectArtifactTest {

    private static final String POM = "<project></project>";

    private final MavenProject project = new MavenProject();

    @Provides
    MavenProject realProject() {
        DefaultArtifactHandler artifactHandler = new DefaultArtifactHandler("jar");
        artifactHandler.setLanguage("java");

        Artifact artifact = new DefaultArtifact(
                "org.example", "my-project", "1.0", Artifact.SCOPE_COMPILE, "jar", null, artifactHandler);

        project.setArtifact(artifact);
        return project;
    }

    @Test
    @InjectMojo(pom = POM, goal = "test:test-plugin:0.0.1-SNAPSHOT:provides")
    void projectArtifactHasJavaLanguage(ProvidesInjectMojo mojo) {
        assertSame(project, mojo.getProject());
        assertEquals(
                "java", mojo.getProject().getArtifact().getArtifactHandler().getLanguage());
        assertEquals("jar", mojo.getProject().getArtifact().getType());
    }
}
