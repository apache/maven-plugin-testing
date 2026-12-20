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
package org.apache.maven.api.plugin.testing;

import java.nio.file.Path;

import org.apache.maven.plugin.Mojo;
import org.codehaus.plexus.util.xml.Xpp3Dom;

/**
 * Looks up mojos from a test, where an {@link InjectMojo} parameter is not an option: in a {@code @BeforeEach}
 * method, in a helper, or to look up several mojos with different configurations in one test.
 *
 * <p>Obtain it with {@code @Inject} in a class annotated with {@link MojoTest}:</p>
 * <pre>
 * {@code
 * @MojoTest
 * class MyMojoTest {
 *     @Inject
 *     MojoLookup mojos;
 *
 *     @Test
 *     void configured() throws Exception {
 *         MyMojo mojo = mojos.lookup("my-goal", "<configuration><name>value</name></configuration>");
 *         mojo.execute();
 *     }
 * }
 * }
 * </pre>
 *
 * <p>A mojo is looked up the same way as an {@link InjectMojo} parameter: {@code goal} has the forms of
 * {@link InjectMojo#goal()}, the descriptor's defaults and aliases are applied, and the configuration is evaluated
 * against the session, project and execution of the test. The configuration, in order of precedence, is the one
 * passed to the call, then the {@link MojoParameter}s of the test method and the test class, then the plugin
 * configuration of the POM. Each call returns a new mojo instance, unless the instantiation strategy of the mojo
 * descriptor says otherwise.</p>
 *
 * <p><b>Note:</b> the session, the project and the execution are shared by all lookups of a test. Every lookup
 * clears the invocations recorded on them, resets the POM file of the project to the POM of that lookup (none, for
 * a lookup without a POM, so {@code project.getFile()} is then {@code null}), and replaces the mojo descriptor of
 * the execution. Verify them before the next lookup.</p>
 *
 * @see MojoTest
 * @see InjectMojo
 * @since 3.6.0
 */
public interface MojoLookup {

    /**
     * Looks up the mojo of the goal, configured from the POM of the test, if there is one, and from the
     * {@link MojoParameter}s of the test.
     *
     * @param goal the goal, in the forms of {@link InjectMojo#goal()}
     * @param <T> the type of the mojo
     * @return a new mojo instance
     * @throws Exception if the mojo cannot be looked up or configured
     */
    <T extends Mojo> T lookup(String goal) throws Exception;

    /**
     * Looks up the mojo of the goal, with a configuration that wins over everything else.
     *
     * @param goal the goal, in the forms of {@link InjectMojo#goal()}
     * @param configurationXml the configuration, an XML document whose root element is {@code <configuration>}
     * @param <T> the type of the mojo
     * @return a new mojo instance
     * @throws Exception if the mojo cannot be looked up or configured
     * @throws IllegalArgumentException if the root element of the XML is not {@code <configuration>}
     */
    <T extends Mojo> T lookup(String goal, String configurationXml) throws Exception;

    /**
     * Looks up the mojo of the goal, with a configuration that wins over everything else. The children of
     * {@code configuration} are the mojo parameters; the argument is not changed.
     *
     * @param goal the goal, in the forms of {@link InjectMojo#goal()}
     * @param configuration the configuration, whose root element must be {@code <configuration>}
     * @param <T> the type of the mojo
     * @return a new mojo instance
     * @throws Exception if the mojo cannot be looked up or configured
     * @throws IllegalArgumentException if the root element of the configuration is not {@code <configuration>}
     */
    <T extends Mojo> T lookup(String goal, Xpp3Dom configuration) throws Exception;

    /**
     * Looks up the mojo of the goal, configured from the given POM as an {@code @InjectMojo(pom = "file:...")}
     * parameter is: a relative path is resolved against the test basedir.
     *
     * @param goal the goal, in the forms of {@link InjectMojo#goal()}
     * @param pom the POM
     * @param <T> the type of the mojo
     * @return a new mojo instance
     * @throws java.io.FileNotFoundException if the POM does not exist ("No such file: &lt;path&gt;")
     * @throws Exception if the mojo cannot be looked up or configured
     */
    <T extends Mojo> T lookup(String goal, Path pom) throws Exception;
}
