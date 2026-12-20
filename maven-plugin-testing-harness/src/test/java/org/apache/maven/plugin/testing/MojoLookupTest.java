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

import java.io.FileNotFoundException;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.apache.maven.api.plugin.testing.MojoLookup;
import org.apache.maven.api.plugin.testing.MojoParameter;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.project.MavenProject;
import org.codehaus.plexus.util.xml.Xpp3Dom;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MojoLookupTest {

    private static final String GOAL = "test:test-plugin:0.0.1-SNAPSHOT:parameters";

    private static final String POM_RESOURCE = "/projects/basedir-set-by-annotation-classpath/pom.xml";

    private static final String POM_PLAIN = "i-have-a-basedir-set-by-annotation-classpath";

    private static Path pom() throws Exception {
        return Paths.get(MojoLookupTest.class.getResource(POM_RESOURCE).toURI());
    }

    @MojoTest
    @Nested
    class Lookups {

        @Inject
        MojoLookup mojos;

        ParametersMojo fromBeforeEach;

        @BeforeEach
        void lookupInBeforeEach() throws Exception {
            fromBeforeEach = mojos.lookup("parameters", "<configuration><plain>early</plain></configuration>");
        }

        @Test
        void lookupInBeforeEachWorks() {
            assertEquals("early", fromBeforeEach.getPlain());
        }

        @Test
        void goalOnly() throws Exception {
            ParametersMojo mojo = mojos.lookup(GOAL);
            assertNull(mojo.getPlain());
            assertEquals("default", mojo.getWithDefault());
        }

        @Test
        void configurationXml() throws Exception {
            ParametersMojo mojo = mojos.lookup(
                    "parameters",
                    "<configuration><plain>xml</plain><aliased>by alias</aliased>"
                            + "<items><item>a</item><item>b</item></items></configuration>");
            assertEquals("xml", mojo.getPlain());
            assertEquals("by alias", mojo.getWithAlias());
            assertEquals(2, mojo.getItems().size());
            assertEquals("default", mojo.getWithDefault());
        }

        @Test
        void configurationXmlRootMustBeConfiguration() {
            assertThrows(IllegalArgumentException.class, () -> mojos.lookup(GOAL, "<plain>xml</plain>"));
        }

        @Test
        void configurationDom() throws Exception {
            Xpp3Dom configuration = new Xpp3Dom("configuration");
            Xpp3Dom plain = new Xpp3Dom("plain");
            plain.setValue("dom");
            configuration.addChild(plain);

            ParametersMojo mojo = mojos.lookup(GOAL, configuration);

            assertEquals("dom", mojo.getPlain());
            assertEquals(1, configuration.getChildCount());
            assertEquals("dom", configuration.getChild("plain").getValue());
        }

        @Test
        void pomPath() throws Exception {
            ParametersMojo mojo = mojos.lookup(GOAL, pom());
            assertEquals(POM_PLAIN, mojo.getPlain());
        }

        @Test
        void everyLookupReturnsANewMojo() throws Exception {
            ParametersMojo first = mojos.lookup(GOAL, "<configuration><plain>one</plain></configuration>");
            ParametersMojo second = mojos.lookup(GOAL, "<configuration><plain>two</plain></configuration>");

            assertNotSame(first, second);
            assertEquals("one", first.getPlain());
            assertEquals("two", second.getPlain());
        }

        @ParameterizedTest
        @ValueSource(strings = {"one", "two"})
        void worksInAParameterizedTest(String value) throws Exception {
            ParametersMojo mojo = mojos.lookup(GOAL, "<configuration><plain>" + value + "</plain></configuration>");
            assertEquals(value, mojo.getPlain());
        }

        @Test
        void configurationDomRootMustBeConfiguration() {
            assertThrows(IllegalArgumentException.class, () -> mojos.lookup(GOAL, new Xpp3Dom("plain")));
        }

        @Test
        void missingPomFails() {
            Path missing = Paths.get("no", "such", "pom.xml");
            FileNotFoundException e = assertThrows(FileNotFoundException.class, () -> mojos.lookup(GOAL, missing));
            assertTrue(e.getMessage().startsWith("No such file: "), e.getMessage());
            assertTrue(e.getMessage().endsWith(missing.toString()), e.getMessage());
        }
    }

    @MojoTest
    @MojoParameter(name = "plain", value = "class")
    @Nested
    class Precedence {

        @Inject
        MojoLookup mojos;

        @Test
        void parameterBeatsPom() throws Exception {
            ParametersMojo mojo = mojos.lookup(GOAL, pom());
            assertEquals("class", mojo.getPlain());
        }

        @Test
        @MojoParameter(name = "plain", value = "method")
        void methodParameterBeatsClassParameter() throws Exception {
            ParametersMojo mojo = mojos.lookup(GOAL);
            assertEquals("method", mojo.getPlain());
        }

        @Test
        @MojoParameter(name = "plain", value = "method")
        void runtimeConfigurationBeatsParameters() throws Exception {
            ParametersMojo mojo = mojos.lookup(GOAL, "<configuration><plain>runtime</plain></configuration>");
            assertEquals("runtime", mojo.getPlain());
        }

        @Test
        void runtimeConfigurationBeatsPom() throws Exception {
            Xpp3Dom configuration = new Xpp3Dom("configuration");
            // different parameter, so that the pom's plain only survives if it ranks above the class parameter
            Xpp3Dom withAlias = new Xpp3Dom("withAlias");
            withAlias.setValue("runtime");
            configuration.addChild(withAlias);

            ParametersMojo mojo = mojos.lookup(GOAL, configuration);

            assertEquals("runtime", mojo.getWithAlias());
            assertEquals("class", mojo.getPlain());
        }
    }

    @MojoTest(projectFromPom = true)
    @Nested
    class WithProjectFromPom {

        @Inject
        MojoLookup mojos;

        @Inject
        MavenProject project;

        @Test
        void pomPathPopulatesTheProject() throws Exception {
            ParametersMojo mojo = mojos.lookup(GOAL, pom());

            assertEquals("test-test", project.getArtifactId());
            assertEquals(POM_PLAIN, mojo.getPlain());
        }

        @Test
        void lastLookupWins() throws Exception {
            mojos.lookup(GOAL, pom());
            mojos.lookup(GOAL);

            // a lookup without a pom leaves the project as the last one with a pom made it
            assertEquals("test-test", project.getArtifactId());
        }

        @Test
        void lookupWithoutPomResetsThePomFileOfTheProject() throws Exception {
            mojos.lookup(GOAL, pom());
            assertNotNull(project.getFile());

            mojos.lookup(GOAL);

            assertNull(project.getFile());
        }

        @Test
        void projectStaysUnpopulatedWithoutPom() throws Exception {
            ParametersMojo mojo =
                    mojos.lookup(GOAL, "<configuration><plain>${project.artifactId}</plain></configuration>");
            // no pom was selected for this lookup: the project is still unpopulated
            assertEquals("empty-project", mojo.getPlain());
        }
    }
}
