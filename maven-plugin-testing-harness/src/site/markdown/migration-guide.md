title: Migrate from AbstractMojoTestCase and MojoRule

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

## Migrate from AbstractMojoTestCase and MojoRule

This guide shows how to move a test written for `AbstractMojoTestCase` or `MojoRule` (JUnit 3 and JUnit 4) to
`@MojoTest` (JUnit 5).
The old classes are deprecated since `3.4.0`.
They still ship in `3.6.0`, and you can migrate one test class at a time.

The guide follows the order of a typical test: dependencies, class skeleton, getting a mojo, parameters, components,
session and project, execution, stubs, test resources and helpers.
It ends with the differences in behavior that you can notice after the move.
The page [Migration to 3.4.0+](migration-3.4.0.html) holds the first recipes, including the move from `implementation=`
stubs to `@Provides`.

Features marked "since 3.6.0" are not in earlier releases.

### Dependencies

Replace the JUnit 4 dependencies with JUnit 5 when no test uses a legacy class any more.

```xml
<dependencies>
  <dependency>
    <groupId>org.apache.maven.plugin-testing</groupId>
    <artifactId>maven-plugin-testing-harness</artifactId>
    <scope>test</scope>
  </dependency>
  <dependency>
    <groupId>org.junit.jupiter</groupId>
    <artifactId>junit-jupiter</artifactId>
    <scope>test</scope>
  </dependency>
  <!-- only if your tests import Mockito directly -->
  <dependency>
    <groupId>org.mockito</groupId>
    <artifactId>mockito-core</artifactId>
    <scope>test</scope>
  </dependency>
</dependencies>
```

Keep the following points in mind:

- The harness declares `junit:junit` as optional.
  A project that still has legacy tests must declare `junit:junit` itself.
  Remove it, and `junit-vintage-engine`, after the last legacy test is gone.
- The harness depends on Mockito, so the injected session, project and execution work without further setup.
- The harness reads the plugin descriptor `META-INF/maven/plugin.xml` from the test classpath, as before.
  Generate it with `maven-plugin-plugin` before the tests run, which is the default for a plugin project.

### Class skeleton

Replace

```java
public class MyMojoTest extends AbstractMojoTestCase {

    @Override
    protected void setUp() throws Exception {
        super.setUp();
        // prepare
    }

    @Override
    protected void tearDown() throws Exception {
        // clean up
        super.tearDown();
    }

    public void testSomething() throws Exception {
        // ...
    }
}
```

or the JUnit 4 form

```java
public class MyMojoTest {

    @Rule
    public MojoRule rule = new MojoRule();

    @Before
    public void before() {
        // prepare
    }

    @Test
    public void testSomething() throws Exception {
        // ...
    }

    @Test
    @WithoutMojo
    public void testWithoutMojo() {
        // ...
    }
}
```

by

```java
@MojoTest
class MyMojoTest {

    @BeforeEach
    void before() {
        // prepare
    }

    @AfterEach
    void after() {
        // clean up
    }

    @Test
    void testSomething() throws Exception {
        // ...
    }

    @Test
    void testWithoutMojo() {
        // ...
    }
}
```

The following table lists what changes:

| Before | After |
|---|---|
| `extends AbstractMojoTestCase` | `@MojoTest` on the class, no superclass |
| `@Rule MojoRule` | `@MojoTest` on the class |
| `setUp()` with `super.setUp()` | `@BeforeEach`, no call to a superclass |
| `tearDown()` with `super.tearDown()` | `@AfterEach`, no call to a superclass |
| JUnit 4 `@Before`, `@After` | `@BeforeEach`, `@AfterEach` |
| `@WithoutMojo` | Nothing. A test that does not declare a mojo parameter does not look up a mojo. |
| `testXxx` method names, `public` methods | `@Test` methods, any name, package-private is fine |
| `junit.framework.Assert`, `org.junit.Assert` | `org.junit.jupiter.api.Assertions` |

### Get a mojo

A mojo is a parameter of the test method.
Annotate the method, or the parameter, with `@InjectMojo`.

| Before | After |
|---|---|
| `lookupMojo("goal", pom)` | `@InjectMojo(goal = "goal", pom = "path/to/pom.xml")` |
| `lookupMojo(groupId, artifactId, version, "goal", pom)` | `@InjectMojo(goal = "groupId:artifactId:version:goal", pom = "...")` |
| `lookupEmptyMojo("goal", pom)` | `@InjectMojo(goal = "goal")` without `pom` |
| `lookupConfiguredMojo(project, "goal")`, `lookupConfiguredMojo(session, execution)` | `@InjectMojo`, or `MojoLookup` (see below) |
| `configureMojo(mojo, artifactId, pom)` | `MojoLookup.lookup(goal, pomPath)`. See [known gaps](#Known_gaps). |
| `extractPluginConfiguration(artifactId, pom)` | `MojoExtension.extractPluginConfiguration(artifactId, pomDom)`, a static method |

Replace

```java
MyMojo mojo = (MyMojo) lookupMojo("goal", new File("src/test/resources/unit/pom.xml"));
```

by

```java
@Test
@InjectMojo(goal = "parameters", pom = "src/test/projects/explicit/pom.xml")
void mojoFromPom(ParametersMojo mojo) {
    assertEquals("explicitValue", mojo.getPlain());
}
```

The `goal` is either the goal name of your plugin or the full `groupId:artifactId:version:goal`.
The `pom` is a path relative to the base directory of the test.
It can also start with `file:` or `classpath:`, or be an inline POM that starts with `<`.
The harness takes only the plugin configuration from the POM.
The descriptor defaults and aliases of the mojo parameters apply in every case.

Replace

```java
MyMojo mojo = (MyMojo) lookupEmptyMojo("goal", pom);
```

by an `@InjectMojo` without `pom`:

```java
@Test
@InjectMojo(goal = "parameters")
void mojoWithoutPom(ParametersMojo mojo) {
    assertNull(mojo.getPlain());
    assertEquals("default", mojo.getWithDefault());
}
```

Use `@Basedir` where the test resources, and the `pom.xml` to read, are in one directory.
The value is a classpath resource of the test class or a path relative to the working directory.
`${basedir}` is the plugin project directory.
Without a `pom` attribute, the harness reads `pom.xml` from that directory.

```java
@Test
@Basedir("/projects/basedir-set-by-annotation-classpath")
@InjectMojo(goal = "parameters")
void mojoFromBasedir(ParametersMojo mojo) {
    assertEquals("i-have-a-basedir-set-by-annotation-classpath", mojo.getPlain());
}
```

Replace `extractPluginConfiguration(artifactId, pom)` by the static method of `MojoExtension`.
It returns an `Xpp3Dom`, and an empty `<configuration/>` element if the POM does not configure the plugin.
It never throws `ConfigurationException`.

```java
Xpp3Dom pomDom = Xpp3DomBuilder.build(Files.newBufferedReader(pom, StandardCharsets.UTF_8));

Xpp3Dom configuration = MojoExtension.extractPluginConfiguration("test-plugin", pomDom);
```

#### Look up a mojo inside the test

An `@InjectMojo` parameter does not help in a `@BeforeEach` method, in a helper, or when one test needs several mojos with
different configurations.
Since 3.6.0, inject `MojoLookup` for these cases.

```java
@MojoTest
class MyMojoTest {

    @Inject
    private MojoLookup mojos;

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
```

Keep the following points in mind:

- `lookup(goal)`, `lookup(goal, String)`, `lookup(goal, Xpp3Dom)` and `lookup(goal, Path)` return a new mojo on every call, unless the mojo descriptor sets another instantiation strategy.
- The root element of the configuration, as a string or as an `Xpp3Dom`, must be `<configuration>`.
- `lookup(goal, Path)` fails with a `FileNotFoundException` when the POM does not exist.
- A lookup without a POM resets the POM file of the shared project, so `project.getFile()` is then `null`.
- The configuration you pass wins over `@MojoParameter` on the method and on the class, and these win over the POM.
- The session, the project and the execution are shared by all lookups of one test.
  Each lookup clears the invocations that Mockito recorded on them, so verify a call before the next lookup.

### Parameters

Replace `MojoParameters.newParameter` and the `Xpp3Dom...` arguments of `executeMojo` by `@MojoParameter`.

Replace

```java
Xpp3Dom plain = MojoParameters.newParameter("plain", "value");
executeMojo(project, "goal", plain);
```

by

```java
@Test
@InjectMojo(goal = "parameters")
@MojoParameter(name = "plain", value = "value")
void parameter(ParametersMojo mojo) throws Exception {
    mojo.execute();
}
```

Keep the following points in mind:

- Repeat `@MojoParameter` for more parameters.
  `@MojoParameters` is the container that Java adds for you.
- Put `@MojoParameter` on the class to set a parameter for every mojo of that class.
  An annotation on the method adds to, and for the same name overrides, the one on the class when you use `MojoLookup`.
- A value can use expressions such as `${property}`.
  The harness evaluates them against the injected session, so set user properties in a `@BeforeEach` method with
  `session.getUserProperties().setProperty(...)`.
- Since 3.6.0, the value is parsed as XML by default, so it can set a list or a complex parameter.
  Set `xml = false` when the value is plain text that contains `<` or `&`.

```java
@MojoParameter(name = "items", value = "<item>one</item><item>two</item>")
@MojoParameter(name = "plain", value = "a < b && b < c", xml = false)
```

The page [Testing Complex Mojo Parameters](examples/complex-mojo-parameters.html) has more examples.

### Components

Replace

```java
MyComponent component = lookup(MyComponent.class);
PlexusContainer container = getContainer();
```

by field injection in the test class:

```java
@Inject
private MyComponent component;

@Inject
private PlexusContainer container;
```

Replace the overrides that register your own components or modules by `@Provides` methods in the test class.
A `@Provides` method for `MavenSession`, `MavenProject`, `MojoExecution` or `Log` replaces the default object that the
extension injects, so you can use it to replace one with your own object or a mock.

```java
@MojoTest
class MyMojoTest {

    @Provides
    Greeter greeter() {
        return () -> "hello";
    }

    @Inject
    private Greeter greeter;
}
```

| Before | After |
|---|---|
| `lookup(Role.class)`, `lookup(role, hint)` | `@Inject` |
| `getContainer()` | `@Inject PlexusContainer` |
| `addGuiceModules(modules)` | `@Provides` methods |
| `setupContainer()` | `@Provides` methods, or a subclass of `MojoExtension` |
| `setupContainerConfiguration()` | A subclass of `MojoExtension`, see [below](#Subclass_the_extension) |
| `getPluginDescriptorLocation()`, `getPluginDescriptorPath()` | A subclass of `MojoExtension` |

#### Subclass the extension

When you must change the container configuration or the location of the plugin descriptor, subclass `MojoExtension`
and register the subclass with `@ExtendWith`.
Do not add `@MojoTest` to the same class, because it registers the original extension.

```java
@ExtendWith(CustomExtension.class)
class MyMojoTest {
    // ...
}

public class CustomExtension extends MojoExtension {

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
```

The options of `@MojoTest` do not apply to such a test.
See [Behavior differences](#Behavior_differences).

### Session, project and execution

The legacy base class builds a real `MavenSession`, `MavenProject` and `MojoExecution` for each mojo.
`@MojoTest` injects three objects that you can use, change or replace:

- `MavenSession` is a Mockito mock.
  Its user and system properties are empty `Properties` objects.
  Other methods return the Mockito defaults until you stub them.
- `MavenProject` is a Mockito spy of a plain `MavenProject` that the harness does not build from your POM.
  Its build directories and resources point to `target` and `src` of the test base directory.
- `MojoExecution` is a Mockito spy.
  The harness sets the descriptor of the mojo you look up.
  Since 3.6.0, its `getConfiguration()` returns the configuration that was applied to the mojo.

| Before | After |
|---|---|
| `newMavenSession(project)` | `@Inject MavenSession`, or `@MojoTest(realRepositorySession = true)` |
| `newMojoExecution(goal)` | `@Inject MojoExecution` |
| `readMavenProject(basedir)` | `@MojoTest(projectFromPom = true)`, or an injected `ProjectBuilder` |
| A project or session of your own | A `@Provides` method |

Customize the injected session in the test, as in the example of the page [Migration to 3.4.0+](migration-3.4.0.html):

```java
@Inject
private MavenSession session;

@Inject
private MavenProject project;

@Test
void sessionProperties() {
    session.getUserProperties().setProperty("some.property", "some value");
    Mockito.when(session.getProjects()).thenReturn(Collections.singletonList(project));
}
```

#### Populate the project from the POM

Since 3.6.0, set `projectFromPom = true` and the harness sets the model of the POM on the injected project.
The group, artifact, version, packaging, properties, modules and dependencies are then available through
`MavenProject`, and `getOriginalModel()` returns the POM as written, without the defaults of the harness.

```java
@MojoTest(projectFromPom = true)
class MyMojoTest {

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
```

Keep the following points in mind:

- The harness populates the project when it looks up a mojo, so a `@BeforeEach` method sees an unpopulated project.
- When one test looks up several mojos with different POMs, the project holds the last one.
- The harness reads the POM as is.
  It resolves no parent and interpolates nothing, and it uses the directories of the POM as written, so relative paths stay relative.
- A missing `groupId`, `artifactId` or `version` keeps the harness default (`unknown`, `empty-project`, `0`); none is taken from `<parent>`.
- A POM whose root element is not `<project>`, such as an inline `<configuration>`, leaves the project unchanged.
- A project that you provide with `@Provides` is never changed.

#### Build a real project

When the test needs a project that Maven built, with its parent resolved and its properties interpolated, inject the
`ProjectBuilder`, as `MojoRule.readMavenProject` did:

```java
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
```

This project is not the injected one.
To hand a project to a mojo, use `projectFromPom` or a `@Provides` method.
The section [Use a real project and artifact](examples/artifact.html#Use_a_real_project_and_artifact) of the page
[Testing Project Artifact](examples/artifact.html) shows how to create a real `MavenProject` and a real `Artifact`
without stubs.

#### Resolve artifacts

Set `realRepositorySession = true` when the mojo resolves artifacts.
The session then has a real repository session and a local repository in `target/local-repo` of the test base
directory.
The page [Testing Repositories](examples/repositories.html) shows how to change them.

```java
@MojoTest(realRepositorySession = true)
class MyMojoTest {
    // ...
}
```

### Execute a mojo

`executeMojo(...)` of the legacy classes did four things: it entered the session scope and the mojo execution scope,
seeded them with the session, project and execution, configured the mojo and ran it, and then called the
`MojoExecutionListener` components.

With `@MojoTest`, the scopes are entered before each test and exited after it, and they are seeded with the injected
session, project and execution.
Components that take a `Provider<MavenSession>` or a `Provider<MavenProject>` work without further code.
Replace `executeMojo` by a call of `execute()`.

```java
@Inject
private Log log;

@Test
@InjectMojo(goal = "parameters")
@MojoParameter(name = "plain", value = "value")
void mojoIsExecuted(ParametersMojo mojo) throws Exception {
    mojo.execute();

    verify(log).info("Plain value = value");
}
```

The injected `Log` is a Mockito spy, so you can verify the messages of the mojo.

The harness does not call listeners.
When your test needs them, call them yourself:

```java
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
void listenersAreFiredByHand(ParametersMojo mojo) throws Exception {
    mojo.execute();

    MojoExecutionEvent event = new MojoExecutionEvent(session, project, execution, mojo);
    for (MojoExecutionListener listener : container.lookupList(MojoExecutionListener.class)) {
        listener.afterMojoExecutionSuccess(event);
    }
}
```

### Stubs

Replace `implementation=` attributes in the POM by `@Provides` methods, as the page
[Migration to 3.4.0+](migration-3.4.0.html) shows.

Whether you can keep a stub class depends on the class:

- `MavenProjectStub`, `ArtifactStub`, `ArtifactStubFactory`, `DefaultArtifactHandlerStub` and `StubArtifactRepository`
  are not deprecated in 3.6.0.
  You can return them from a `@Provides` method.
  A real `MavenProject` and `DefaultArtifact` often make the test shorter, see
  [Use a real project and artifact](examples/artifact.html#Use_a_real_project_and_artifact).
- `SilentLog` is deprecated since 3.6.0.
  Inject the `Log` instead, or provide a Mockito mock of `Log`.
  For a Plexus `Logger`, use a mock of `Logger` or an SLF4J logger.
- `ConfigurationException` is deprecated since 3.6.0 and has no replacement.
  Only the deprecated `AbstractMojoTestCase.extractPluginConfiguration` throws it.
- `MojoLogWrapper` and `ResolverExpressionEvaluatorStub` are deprecated, see [Helpers](#Helpers).

### Test resources

`TestResources` is a JUnit 4 rule that copies a test project to a clean directory.
Use `@TempDir` from JUnit 5 and the `java.nio.file` API.
The directory is clean for each test and JUnit deletes it afterward.
The old `target/test-projects` directory kept the copy for you to inspect.

| `TestResources` | Replacement |
|---|---|
| `getBasedir(project)` | `@TempDir` and a copy of `src/test/projects/<project>`, see below |
| `cp(basedir, from, to)` | `Files.copy` |
| `assertFileContents(basedir, expected, actual)` | `assertEquals` on the contents from `Files.readAllBytes` |
| `assertDirectoryContents(dir, paths...)` | `assertEquals` on a sorted list from `Files.walk` |
| `touch(basedir, path)` | `Files.setLastModifiedTime` |
| `rm(basedir, path)` | `Files.delete` |
| `create(basedir, paths...)` | `Files.createDirectories` and `Files.createFile` |

Copy a project directory like this.
To look up a mojo for the copy, pass the path of its `pom.xml` to `MojoLookup`.

```java
@TempDir
Path basedir;

@Inject
private MojoLookup mojos;

private Path copyProject(String project, Path target) throws IOException {
    Path source = Paths.get("src/test/projects", project);
    Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
        @Override
        public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
            Files.createDirectories(target.resolve(source.relativize(dir).toString()));
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
            Files.copy(file, target.resolve(source.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
            return FileVisitResult.CONTINUE;
        }
    });
    return target;
}

@Test
void mojoFromTheCopy() throws Exception {
    Path project = copyProject("explicit", basedir.resolve("work"));

    ParametersMojo mojo = mojos.lookup("parameters", project.resolve("pom.xml"));

    assertEquals("explicitValue", mojo.getPlain());
}
```

### Helpers

The helpers of the legacy classes are static methods of `MojoExtension`.

| Before | After |
|---|---|
| `getVariableValueFromObject(object, name)` | `MojoExtension.getVariableValueFromObject(object, name)` |
| `getVariablesAndValuesFromObject(object)` | `MojoExtension.getVariablesAndValuesFromObject(object)` |
| `setVariableValueToObject(object, name, value)` | `MojoExtension.setVariableValueToObject(object, name, value)` |
| `getBasedir()`, `getTestFile(path)` | `MojoExtension.getBasedir()`, `MojoExtension.getTestFile(path)` |
| `MojoLogWrapper`, `SilentLog` | The injected `Log` |
| `ResolverExpressionEvaluatorStub` | `PluginParameterExpressionEvaluator` with the injected session and execution |

```java
String plain = MojoExtension.getVariableValueFromObject(mojo, "plain");
MojoExtension.setVariableValueToObject(mojo, "plain", "other");
File pom = MojoExtension.getTestFile("pom.xml");
```

`getBasedir()` and `getTestFile(path)` refer to the base directory of the test: the `@Basedir` of the test if it has
one, and otherwise the plugin project directory.

To silence the log, or to verify it without the logger output, return a mock from a `@Provides` method:

```java
@Provides
Log log() {
    return Mockito.mock(Log.class);
}

@Inject
private Log log;
```

To evaluate an expression, as `ResolverExpressionEvaluatorStub` did:

```java
session.getUserProperties().setProperty("some.property", "some value");

Object value = new PluginParameterExpressionEvaluator(session, execution).evaluate("${some.property}");
```

### Behavior differences

Check the following points after you migrate a test that passed before:

- The injected project is a spy of a plain `MavenProject`.
  The harness does not build it, so the POM does not give it a version, parent, dependencies or interpolated
  properties.
  Use `projectFromPom` or the `ProjectBuilder` for these.
- The injected session is a mock, so most of its methods return `null` or empty values.
  Stub the ones that your mojo calls.
- Each lookup clears the invocations recorded on the session, the project and the execution.
- The mojo gets the injected `Log`, which is a spy that writes through SLF4J.
  Configure an SLF4J binding in the test scope to see or hide the output.
- Since 3.6.0, the harness fixes three differences from a Maven build:
  - It configures the mojo with the component configurator that the mojo descriptor names, and not always with the
    basic configurator.
  - The injected `MojoExecution` carries the configuration that was applied to the mojo.
  - The `PluginDescriptor` has the plugin artifact and the artifacts set, so a mojo can locate its own JAR.
- A test class that uses a subclass of `MojoExtension` through `@ExtendWith` cannot use the options of `@MojoTest`.
  `realRepositorySession` and `projectFromPom` are read from the `@MojoTest` annotation, so they are off.

### Known gaps

The following legacy features have no equivalent in `@MojoTest`:

- `configureMojo(mojo, artifactId, pom)` and `configureMojo(mojo, pluginConfiguration)` configure an instance that you
  created with `new`.
  The extension configures only mojos that it looks up from the plugin descriptor.
  Add the goal to the descriptor and use `@InjectMojo` or `MojoLookup`, or set fields with
  `MojoExtension.setVariableValueToObject`.
- `lookupConfiguredMojo(project, goal)` takes the configuration from the plugins of a project that you built.
  The extension takes it from a POM file or string.
  Pass the path of the POM file to `MojoLookup.lookup(goal, pomPath)`.
  This reads the plugin configuration of that file only, and does not merge a parent POM.
