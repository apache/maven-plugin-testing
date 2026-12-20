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

import javax.inject.Inject;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.apache.maven.api.di.Provides;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Annotation that enables Maven plugin (Mojo) testing support in JUnit tests.
 * When applied to a test class, it automatically sets up the testing environment
 * for Maven plugins, including dependency injection and parameter resolution.
 *
 * <p>This annotation works in conjunction with {@link InjectMojo} and {@link MojoParameter}
 * to provide a comprehensive testing framework for Maven plugins. It automatically registers
 * the {@link MojoExtension} which handles the plugin lifecycle and dependency injection.</p>
 *
 * <p>Example usage:</p>
 * <pre>
 * {@code
 * @MojoTest
 * class MyMojoTest {
 *     @Inject
 *     private SomeComponent component;
 *
 *     @Test
 *     @InjectMojo(goal = "my-goal")
 *     @MojoParameter(name = "parameter", value = "value")
 *     void testMojoExecution(MyMojo mojo) {
 *         // mojo is instantiated with the specified parameters
 *         // component is automatically injected
 *         mojo.execute();
 *         // verify execution results
 *     }
 *
 *     @Provides
 *     SomeComponent provideMockedComponent() {
 *         return mock(SomeComponent.class);
 *     }
 * }
 * }
 * </pre>
 *
 * <p>The annotation supports:</p>
 * <ul>
 *   <li>Automatic Mojo instantiation and configuration</li>
 *   <li>Parameter injection via {@link MojoParameter}</li>
 *   <li>Component injection via {@link Inject}</li>
 *   <li>Mock component injection via {@link Provides}</li>
 *   <li>Custom POM configuration via {@link InjectMojo#pom()}</li>
 *   <li>Base directory configuration for test resources via {@link Basedir}</li>
 * </ul>
 *
 *
 * @see MojoExtension
 * @see InjectMojo
 * @see MojoParameter
 * @see Provides
 * @since 4.0.0
 */
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(MojoExtension.class)
@Target(ElementType.TYPE)
public @interface MojoTest {
    /**
     * Indicates whether to use a real repository session for the test.
     * <br>
     * When set to {@code true}, the test will utilize a real repository session,
     * allowing for artifact resolution and repository interactions.
     */
    boolean realRepositorySession() default false;

    /**
     * Indicates whether the project injected into the test and the mojos is populated from the POM of the test.
     * <br>
     * When set to {@code true}, each mojo lookup reads the POM selected for it (see {@link InjectMojo#pom()}) and
     * sets its model on the project created by this extension: {@code groupId}, {@code artifactId},
     * {@code version}, {@code packaging}, properties, dependencies and so on are then available through
     * {@code MavenProject}, and {@code MavenProject.getOriginalModel()} returns the POM as written.
     * The POM is read as is: no parent is resolved and nothing is interpolated, so a
     * {@code groupId}, {@code artifactId} or {@code version} the POM leaves out keeps the value the extension gives
     * the project (it is not inherited from {@code <parent>}). Directories and resources the extension sets up are
     * kept unless the POM's {@code build} section sets its own; those the POM sets, including source directories
     * and the project's source roots, are used as written, so a relative path stays relative. A POM whose root
     * element is not {@code <project>}, such as an inline {@code <configuration>}, does not populate the project.
     * <br>
     * The project is populated at lookup time, so a {@code @BeforeEach} method sees it unpopulated. When a test
     * looks up several mojos with different POMs, the last lookup wins. A project provided by the test with
     * {@link Provides} is never changed.
     *
     * @since 3.6.0
     */
    boolean projectFromPom() default false;
}
