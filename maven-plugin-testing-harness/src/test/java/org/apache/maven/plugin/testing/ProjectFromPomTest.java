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

import javax.inject.Inject;

import java.nio.file.Paths;
import java.util.Arrays;

import org.apache.maven.api.di.Provides;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoExtension;
import org.apache.maven.api.plugin.testing.MojoParameter;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectFromPomTest {

    private static final String GOAL = "test:test-plugin:0.0.1-SNAPSHOT:parameters";

    private static final String POM = "<project>"
            + "<modelVersion>4.0.0</modelVersion>"
            + "<groupId>org.example</groupId>"
            + "<artifactId>from-pom</artifactId>"
            + "<version>1.2.3</version>"
            + "<packaging>pom</packaging>"
            + "<properties><answer>42</answer></properties>"
            + "</project>";

    @MojoTest(projectFromPom = true)
    @Nested
    class Enabled {

        @Inject
        private MavenProject project;

        @Test
        @InjectMojo(pom = POM, goal = GOAL)
        @MojoParameter(name = "plain", value = "${project.artifactId}:${project.version}")
        void inlinePomPopulatesTheProject(ParametersMojo mojo) {
            assertEquals("org.example", project.getGroupId());
            assertEquals("from-pom", project.getArtifactId());
            assertEquals("1.2.3", project.getVersion());
            assertEquals("pom", project.getPackaging());
            assertEquals("42", project.getProperties().getProperty("answer"));
            assertEquals("from-pom:1.2.3", mojo.getPlain());
        }

        @Test
        @InjectMojo(pom = "classpath:/projects/basedir-set-by-annotation-classpath/pom.xml", goal = GOAL)
        void pomFileIsRead(ParametersMojo mojo) {
            assertEquals("test", project.getGroupId());
            assertEquals("test-test", project.getArtifactId());
            assertEquals("1.0-SNAPSHOT", project.getVersion());
            assertNotNull(project.getFile());
        }

        @Test
        @InjectMojo(pom = POM, goal = GOAL)
        void harnessDirectoriesAreKept(ParametersMojo mojo) {
            String basedir = MojoExtension.getBasedir();
            assertEquals(
                    Paths.get(basedir, "target").toString(), project.getBuild().getDirectory());
            assertEquals(
                    Paths.get(basedir, "src", "main", "resources").toString(),
                    project.getBuild().getResources().get(0).getDirectory());
        }

        @Test
        @InjectMojo(
                pom = "<project><artifactId>root</artifactId><modules><module>child</module></modules></project>",
                goal = GOAL)
        void originalModelIsThePomAsWritten(ParametersMojo mojo) {
            assertEquals(Arrays.asList("child"), project.getModules());
            assertEquals("root", project.getOriginalModel().getArtifactId());
            assertEquals(Arrays.asList("child"), project.getOriginalModel().getModules());
            assertNull(project.getOriginalModel().getGroupId());
            assertNull(project.getOriginalModel().getBuild());
            assertNotNull(project.getBuild());
        }

        @Test
        @InjectMojo(goal = GOAL)
        void withoutPomTheProjectIsNotChanged(ParametersMojo mojo) {
            assertEquals("empty-project", project.getArtifactId());
        }

        @Test
        void lastLookupWins(
                @InjectMojo(pom = POM, goal = GOAL) ParametersMojo first,
                @InjectMojo(
                                pom = "<project><groupId>g</groupId><artifactId>second</artifactId>"
                                        + "<version>2</version></project>",
                                goal = GOAL)
                        ParametersMojo second) {
            assertEquals("second", project.getArtifactId());
        }

        @Test
        void secondPomDoesNotInheritTheBuildOfTheFirst(
                @InjectMojo(
                                pom = "<project><groupId>g</groupId><artifactId>first</artifactId><version>1</version>"
                                        + "<build><finalName>first-name</finalName><directory>custom-target</directory>"
                                        + "</build></project>",
                                goal = GOAL)
                        ParametersMojo first,
                @InjectMojo(pom = "<project><artifactId>second</artifactId></project>", goal = GOAL)
                        ParametersMojo second) {
            assertEquals("second", project.getArtifactId());
            assertNull(project.getBuild().getFinalName());
            assertEquals(
                    Paths.get(MojoExtension.getBasedir(), "target").toString(),
                    project.getBuild().getDirectory());
        }

        @Test
        @InjectMojo(
                pom = "<project><artifactId>x</artifactId><build><sourceDirectory>src/custom/java</sourceDirectory>"
                        + "<testSourceDirectory>src/custom/test</testSourceDirectory></build></project>",
                goal = GOAL)
        void sourceRootsFollowThePom(ParametersMojo mojo) {
            assertEquals(Arrays.asList("src/custom/java"), project.getCompileSourceRoots());
            assertEquals(Arrays.asList("src/custom/test"), project.getTestCompileSourceRoots());
        }

        @Test
        @InjectMojo(
                pom = "<project><parent><groupId>pg</groupId><artifactId>pa</artifactId><version>9</version></parent>"
                        + "<artifactId>child</artifactId></project>",
                goal = GOAL)
        void missingCoordinatesKeepTheHarnessDefaultsAndIgnoreTheParent(ParametersMojo mojo) {
            assertEquals("child", project.getArtifactId());
            assertEquals("unknown", project.getGroupId());
            assertEquals("0", project.getVersion());
        }

        @Test
        @InjectMojo(pom = "<configuration><plain>x</plain></configuration>", goal = GOAL)
        void pomWithoutProjectRootLeavesTheProjectAlone(ParametersMojo mojo) {
            assertEquals("empty-project", project.getArtifactId());
            assertEquals("unknown", project.getGroupId());
            assertEquals("0", project.getVersion());
            assertFalse(project.getCompileSourceRoots().isEmpty());
            assertTrue(project.getCompileSourceRoots()
                    .get(0)
                    .endsWith(Paths.get("src", "main", "java").toString()));
        }
    }

    @MojoTest
    @Nested
    class Disabled {

        @Inject
        private MavenProject project;

        @Test
        @InjectMojo(pom = POM, goal = GOAL)
        void projectIsNotPopulatedByDefault(ParametersMojo mojo) {
            assertEquals("empty-project", project.getArtifactId());
            assertEquals("0", project.getVersion());
            assertNull(project.getOriginalModel());
        }
    }

    @MojoTest(projectFromPom = true)
    @Nested
    class ProvidedProject {

        private final MavenProject provided = new MavenProject();

        @Inject
        private MavenProject project;

        @Provides
        MavenProject provideProject() {
            return provided;
        }

        @Test
        @InjectMojo(pom = POM, goal = GOAL)
        void providedProjectIsLeftAlone(ParametersMojo mojo) {
            assertSame(provided, project);
            assertEquals("empty-project", project.getArtifactId());
        }
    }
}
