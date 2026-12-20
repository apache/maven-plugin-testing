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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.maven.api.di.Provides;
import org.apache.maven.api.plugin.testing.Basedir;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoExtension;
import org.apache.maven.api.plugin.testing.MojoLookup;
import org.apache.maven.api.plugin.testing.MojoParameter;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.execution.MojoExecutionEvent;
import org.apache.maven.execution.MojoExecutionListener;
import org.apache.maven.plugin.MojoExecution;
import org.apache.maven.plugin.PluginParameterExpressionEvaluator;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.DefaultProjectBuildingRequest;
import org.apache.maven.project.MavenProject;
import org.apache.maven.project.ProjectBuilder;
import org.apache.maven.project.ProjectBuildingRequest;
import org.codehaus.plexus.ContainerConfiguration;
import org.codehaus.plexus.PlexusContainer;
import org.codehaus.plexus.util.xml.Xpp3Dom;
import org.codehaus.plexus.util.xml.Xpp3DomBuilder;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;

/**
 * The code snippets of the migration guide, so that they compile and pass. Keep them in sync with
 * {@code src/site/markdown/migration-3.4.0.md}.
 */
class MigrationGuideTest {

    interface Greeter {
        String greet();
    }

    @MojoTest
    @Nested
    class GettingAMojo {

        // lookupMojo("parameters", pom)
        @Test
        @InjectMojo(goal = "parameters", pom = "src/test/projects/explicit/pom.xml")
        void mojoFromPom(ParametersMojo mojo) {
            assertEquals("explicitValue", mojo.getPlain());
        }

        // lookupMojo(groupId, artifactId, version, goal, pom)
        @Test
        @InjectMojo(goal = "test:test-plugin:0.0.1-SNAPSHOT:parameters", pom = "src/test/projects/explicit/pom.xml")
        void mojoFromCoordinates(ParametersMojo mojo) {
            assertEquals("explicitValue", mojo.getPlain());
        }

        // lookupEmptyMojo("parameters", pom)
        @Test
        @InjectMojo(goal = "parameters")
        void mojoWithoutPom(ParametersMojo mojo) {
            assertNull(mojo.getPlain());
            assertEquals("default", mojo.getWithDefault());
        }

        @Test
        @Basedir("/projects/basedir-set-by-annotation-classpath")
        @InjectMojo(goal = "parameters")
        void mojoFromBasedir(ParametersMojo mojo) {
            assertEquals("i-have-a-basedir-set-by-annotation-classpath", mojo.getPlain());
        }

        // extractPluginConfiguration("test-plugin", pom)
        @Test
        void pluginConfiguration() throws Exception {
            Xpp3Dom pomDom = Xpp3DomBuilder.build(
                    Files.newBufferedReader(Paths.get("src/test/projects/explicit/pom.xml"), StandardCharsets.UTF_8));

            Xpp3Dom configuration = MojoExtension.extractPluginConfiguration("test-plugin", pomDom);

            assertEquals("explicitValue", configuration.getChild("plain").getValue());
        }
    }

    @MojoTest
    @Nested
    class LookingUpMojosInTheTest {

        @Inject
        private MojoLookup mojos;

        // lookupConfiguredMojo(...), configureMojo(...)
        @Test
        void mojoFromString() throws Exception {
            ParametersMojo mojo = mojos.lookup("parameters", "<configuration><plain>value</plain></configuration>");

            assertEquals("value", mojo.getPlain());
        }

        @Test
        void mojoFromDom() throws Exception {
            Xpp3Dom configuration = new Xpp3Dom("configuration");
            Xpp3Dom plain = new Xpp3Dom("plain");
            plain.setValue("value");
            configuration.addChild(plain);

            ParametersMojo mojo = mojos.lookup("parameters", configuration);

            assertEquals("value", mojo.getPlain());
        }

        @Test
        void mojoFromPomPath() throws Exception {
            ParametersMojo mojo = mojos.lookup("parameters", Paths.get("src/test/projects/explicit/pom.xml"));

            assertEquals("explicitValue", mojo.getPlain());
        }
    }

    @MojoTest
    @MojoParameter(name = "plain", value = "from the class")
    @Nested
    class Parameters {

        // newParameter("plain", "value")
        @Test
        @InjectMojo(goal = "parameters")
        @MojoParameter(name = "withAlias", value = "value")
        void parameters(ParametersMojo mojo) {
            assertEquals("from the class", mojo.getPlain());
            assertEquals("value", mojo.getWithAlias());
        }

        @Test
        @InjectMojo(goal = "parameters")
        @MojoParameter(name = "items", value = "<item>one</item><item>two</item>")
        void listParameter(ParametersMojo mojo) {
            assertEquals(Arrays.asList("one", "two"), mojo.getItems());
        }

        @Test
        @InjectMojo(goal = "parameters")
        @MojoParameter(name = "plain", value = "a < b && b < c", xml = false)
        void plainTextParameter(ParametersMojo mojo) {
            assertEquals("a < b && b < c", mojo.getPlain());
        }
    }

    @MojoTest
    @Nested
    class Components {

        // addGuiceModules(modules), setupContainer()
        @Provides
        Greeter greeter() {
            return () -> "hello";
        }

        // lookup(Greeter.class)
        @Inject
        private Greeter greeter;

        // getContainer()
        @Inject
        private PlexusContainer container;

        @Test
        void componentsAreInjected() throws Exception {
            assertEquals("hello", greeter.greet());
            assertEquals("hello", container.lookup(Greeter.class).greet());
        }
    }

    @MojoTest
    @Nested
    class SessionProjectAndExecution {

        @Inject
        private MavenSession session;

        @Inject
        private MavenProject project;

        @Inject
        private MojoExecution execution;

        @Test
        @InjectMojo(goal = "parameters", pom = "src/test/projects/default/pom.xml")
        void injectedObjectsAreMocksAndSpies(ParametersMojo mojo) {
            assertTrue(mockingDetails(session).isMock());
            assertTrue(mockingDetails(project).isSpy());
            assertTrue(mockingDetails(execution).isSpy());
            // the project is not built from the POM, so it does not carry the POM's coordinates
            assertNotEquals("test-test", project.getArtifactId());
        }

        @Test
        void sessionProperties() throws Exception {
            session.getUserProperties().setProperty("some.property", "some value");
            Mockito.when(session.getProjects()).thenReturn(Collections.singletonList(project));

            assertEquals(1, session.getProjects().size());
        }

        // readMavenProject(basedir)
        @Inject
        private ProjectBuilder projectBuilder;

        @Test
        void builtProject() throws Exception {
            ProjectBuildingRequest request = new DefaultProjectBuildingRequest();
            request.setRepositorySession(new DefaultRepositorySystemSession());
            request.setProcessPlugins(false);
            request.setResolveDependencies(false);

            MavenProject built = projectBuilder
                    .build(Paths.get("src/test/projects/default/pom.xml").toFile(), request)
                    .getProject();

            assertEquals("test-test", built.getArtifactId());
        }
    }

    @MojoTest(projectFromPom = true)
    @Nested
    class ProjectFromThePom {

        @Inject
        private MavenProject project;

        @Test
        @InjectMojo(goal = "parameters", pom = "src/test/projects/default/pom.xml")
        void projectIsPopulated(ParametersMojo mojo) {
            assertEquals("test-test", project.getArtifactId());
            assertEquals("1.0-SNAPSHOT", project.getVersion());
            assertEquals("test-test", project.getOriginalModel().getArtifactId());
        }
    }

    @MojoTest
    @Nested
    class Executing {

        @Inject
        private Log log;

        @Inject
        private MavenSession session;

        @Inject
        private MavenProject project;

        @Inject
        private MojoExecution execution;

        @Inject
        private PlexusContainer container;

        @Test
        @InjectMojo(goal = "parameters")
        @MojoParameter(name = "plain", value = "value")
        void mojoIsExecuted(ParametersMojo mojo) throws Exception {
            mojo.execute();

            verify(log).info("Plain value = value");
        }

        @Test
        @InjectMojo(goal = "parameters")
        void listenersAreFiredByHand(ParametersMojo mojo) throws Exception {
            List<MojoExecutionEvent> events = new ArrayList<>();
            container.addComponent(
                    new MojoExecutionListener() {
                        @Override
                        public void beforeMojoExecution(MojoExecutionEvent event) {}

                        @Override
                        public void afterMojoExecutionSuccess(MojoExecutionEvent event) {
                            events.add(event);
                        }

                        @Override
                        public void afterExecutionFailure(MojoExecutionEvent event) {}
                    },
                    MojoExecutionListener.class,
                    "recording");

            mojo.execute();

            MojoExecutionEvent event = new MojoExecutionEvent(session, project, execution, mojo);
            for (MojoExecutionListener listener : container.lookupList(MojoExecutionListener.class)) {
                listener.afterMojoExecutionSuccess(event);
            }

            assertEquals(1, events.size());
        }
    }

    @ExtendWith(CustomExtension.class)
    @Nested
    class SubclassedExtension {

        @Test
        @InjectMojo(goal = "parameters", pom = "src/test/projects/explicit/pom.xml")
        void mojoIsLookedUp(ParametersMojo mojo) {
            assertEquals("explicitValue", mojo.getPlain());
        }
    }

    // setupContainerConfiguration(), getPluginDescriptorLocation()
    public static class CustomExtension extends MojoExtension {

        @Override
        protected void customizeContainerConfiguration(ContainerConfiguration configuration) {
            super.customizeContainerConfiguration(configuration);
            configuration.setName("custom");
        }

        @Override
        protected String getPluginDescriptorLocation() {
            return "META-INF/maven/plugin.xml";
        }
    }

    @Nested
    class TestResourcesReplacement {

        @TempDir
        Path basedir;

        // TestResources.getBasedir("default")
        private Path copyProject(String project, Path target) throws IOException {
            Path source = Paths.get("src/test/projects", project);
            Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                    Files.createDirectories(
                            target.resolve(source.relativize(dir).toString()));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    Files.copy(
                            file,
                            target.resolve(source.relativize(file).toString()),
                            StandardCopyOption.REPLACE_EXISTING);
                    return FileVisitResult.CONTINUE;
                }
            });
            return target;
        }

        @Test
        void copyAndModify() throws IOException {
            Path project = copyProject("default", basedir.resolve("work"));

            // TestResources.cp(basedir, "pom.xml", "copy.xml")
            Files.copy(project.resolve("pom.xml"), project.resolve("copy.xml"));

            // TestResources.assertFileContents(basedir, "pom.xml", "copy.xml")
            assertEquals(
                    new String(Files.readAllBytes(project.resolve("pom.xml")), StandardCharsets.UTF_8),
                    new String(Files.readAllBytes(project.resolve("copy.xml")), StandardCharsets.UTF_8));

            // TestResources.create(basedir, "src/main/java/A.java")
            Files.createDirectories(project.resolve("src/main/java"));
            Files.createFile(project.resolve("src/main/java/A.java"));

            // TestResources.touch(basedir, "copy.xml")
            Files.setLastModifiedTime(project.resolve("copy.xml"), FileTime.fromMillis(1_000_000L));
            assertEquals(
                    1_000_000L,
                    Files.getLastModifiedTime(project.resolve("copy.xml")).toMillis());

            // TestResources.assertDirectoryContents(basedir, "copy.xml", "pom.xml", ...)
            assertEquals(
                    Arrays.asList("copy.xml", "pom.xml", "src", "src/main", "src/main/java", "src/main/java/A.java"),
                    relativePaths(project));

            // TestResources.rm(basedir, "copy.xml")
            Files.delete(project.resolve("copy.xml"));
            assertFalse(Files.exists(project.resolve("copy.xml")));
        }

        private List<String> relativePaths(Path dir) throws IOException {
            try (Stream<Path> paths = Files.walk(dir)) {
                return paths.filter(p -> !p.equals(dir))
                        .map(p -> dir.relativize(p).toString().replace('\\', '/'))
                        .sorted()
                        .collect(Collectors.toList());
            }
        }
    }

    @MojoTest
    @Nested
    class CopiedProject {

        @TempDir
        Path basedir;

        @Inject
        private MojoLookup mojos;

        @Test
        void mojoFromTheCopy() throws Exception {
            Path pom = Files.copy(Paths.get("src/test/projects/explicit/pom.xml"), basedir.resolve("pom.xml"));

            ParametersMojo mojo = mojos.lookup("parameters", pom);

            assertEquals("explicitValue", mojo.getPlain());
        }
    }

    @MojoTest
    @Nested
    class Logging {

        // a Log that discards everything and that the test can verify
        @Provides
        Log log() {
            return Mockito.mock(Log.class);
        }

        @Inject
        private Log log;

        @Test
        @InjectMojo(goal = "parameters")
        @MojoParameter(name = "plain", value = "value")
        void providedLogIsUsed(ParametersMojo mojo) throws Exception {
            mojo.execute();

            verify(log).info("Plain value = value");
        }
    }

    @MojoTest
    @Nested
    class Expressions {

        @Inject
        private MavenSession session;

        @Inject
        private MojoExecution execution;

        @Test
        void expressionIsEvaluated() throws Exception {
            session.getUserProperties().setProperty("some.property", "some value");

            Object value = new PluginParameterExpressionEvaluator(session, execution).evaluate("${some.property}");

            assertEquals("some value", value);
        }
    }

    @MojoTest
    @Nested
    class Helpers {

        @Test
        @InjectMojo(goal = "parameters")
        @MojoParameter(name = "plain", value = "value")
        void privateFields(ParametersMojo mojo) throws Exception {
            // getVariableValueFromObject(mojo, "plain")
            String plain = MojoExtension.getVariableValueFromObject(mojo, "plain");
            assertEquals("value", plain);

            // setVariableValueToObject(mojo, "plain", "other")
            MojoExtension.setVariableValueToObject(mojo, "plain", "other");
            assertEquals("other", mojo.getPlain());
        }

        @Test
        void testFiles() {
            // getBasedir(), getTestFile("pom.xml")
            assertNotNull(MojoExtension.getBasedir());
            assertTrue(MojoExtension.getTestFile("pom.xml").isFile());
        }
    }
}
