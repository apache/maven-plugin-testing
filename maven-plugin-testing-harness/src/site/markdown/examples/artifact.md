title: Testing Project Artifact
author: Vincent Siveton
date: February 2008

<!--  Licensed to the Apache Software Foundation (ASF) under one -->
<!--  or more contributor license agreements.  See the NOTICE file -->
<!--  distributed with this work for additional information -->
<!--  regarding copyright ownership.  The ASF licenses this file -->
<!--  to you under the Apache License, Version 2.0 (the -->
<!--  "License"); you may not use this file except in compliance -->
<!--  with the License.  You may obtain a copy of the License at -->
<!--  -->
<!--    http://www.apache.org/licenses/LICENSE-2.0 -->
<!--  -->
<!--  Unless required by applicable law or agreed to in writing, -->
<!--  software distributed under the License is distributed on an -->
<!--  "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY -->
<!--  KIND, either express or implied.  See the License for the -->
<!--  specific language governing permissions and limitations -->
<!--  under the License. -->
## Testing Project Artifact


### NOTE

**Note**: This example improves the [cookbook](../getting-started/index.html) to play with artifact handler.


Sometimes, your Mojo uses project artifact and ArtifactHandler mechanisms. For instance, you could need to filter on Java projects, i.e.:

```java
import javax.inject.Inject;

import org.apache.maven.project.MavenProject;

public class MyMojo extends AbstractMojo {
    /**
     * The Maven Project.
     */
    private final MavenProject project;

    @Inject
    MyMojo(MavenProject project) {
        this.project = project;
    }

    public void execute() throws MojoExecutionException {
        // ...

        ArtifactHandler artifactHandler = project.getArtifact().getArtifactHandler();
        if ("java".equals(artifactHandler.getLanguage())) {
            //...
        }

        // ...
    }
}
```

### Create a test

```java
import org.apache.maven.api.di.Provides;import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.handler.ArtifactHandler;
import org.apache.maven.artifact.handler.manager.ArtifactHandlerManager;import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Nested;
import org.mockito.Mockito;

@MojoTest
class ArtifactTest {

    @Inject
    private MavenProject project;

    @Test
    @InjectMojo(goal = "test")
    void testUsingMockito(MyMojo mojo) {
        // Mock ArtifactHandler
        ArtifactHandler artifactHandler = Mockito.mock(ArtifactHandler.class);
        Mockito.when(artifactHandler.getLanguage()).thenReturn("java");

        // Mock Artifact
        Artifact artifact = Mockito.mock(Artifact.class);
        Mockito.when(artifact.getArtifactHandler()).thenReturn(artifactHandler);

        // Set the mocked Artifact to the default provided project
        project.setArtifact(artifact);

        // Now you can test your Mojo logic that depends on the ArtifactHandler
        mojo.execute();
    }

    @Nested
    class NestedTest1 {

        @Inject
        private ArtifactHandlerManager artifactHandlerManager;

        @Provides
        MavenProject stubbedProject() {
            MavenProject stubProject = new CustomMavenProject(); // your custom implementation
            
            ArtifactHandler stubArtifactHandler = new CustomArtifactHandler(); // your custom implementation
            
            // You can also get a real ArtifactHandler from the manager if needed
            ArtifactHandler jarArtifactHandler = artifactHandlerManager.getArtifactHandler("jar");
            
            Artifact stubArtifact = new CustomArtifact(stubArtifactHandler); // your custom implementation
            
            stubProject.setArtifact(stubArtifact);
            return stubProject;
        }

        @Test
        @InjectMojo(goal = "test")
        void testUsingStubbedProject (MyMojo mojo) {
            // Use the stubbed project in your test
            mojo.execute();
        }
    }
}
```


### Use a real project and artifact

The stubs in `org.apache.maven.plugin.testing.stubs` are not needed to give a Mojo a project with an artifact.
`MavenProject`, `DefaultArtifact` and `DefaultArtifactHandler` are plain classes from Maven itself, so a test can create
real instances and hand the project to the Mojo with a `@Provides` method:

```java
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
```

`ProvidesInjectMojo` stands for your own Mojo, which receives the provided `MavenProject` through its constructor. This
test class is part of the harness's own test suite as `RealProjectArtifactTest`, so the snippet is compiled and run
with every build.

The `@Provides` method takes no parameters and must not return `null`. The returned instance replaces the project that
the extension would otherwise create, and it is the one injected into the Mojo and into the test class.
