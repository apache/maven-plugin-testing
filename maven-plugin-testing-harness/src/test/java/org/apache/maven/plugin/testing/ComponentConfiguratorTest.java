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

import java.util.ArrayList;
import java.util.List;

import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoParameter;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.codehaus.plexus.PlexusContainer;
import org.codehaus.plexus.classworlds.realm.ClassRealm;
import org.codehaus.plexus.component.configurator.BasicComponentConfigurator;
import org.codehaus.plexus.component.configurator.ComponentConfigurationException;
import org.codehaus.plexus.component.configurator.ComponentConfigurator;
import org.codehaus.plexus.component.configurator.expression.ExpressionEvaluator;
import org.codehaus.plexus.configuration.PlexusConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@MojoTest
public class ComponentConfiguratorTest {

    private static final String POM = "<project></project>";

    private final List<Object> configured = new ArrayList<>();

    private final List<Throwable> failures = new ArrayList<>();

    @RegisterExtension
    final TestExecutionExceptionHandler swallow = (context, throwable) -> {
        if (context.getRequiredTestMethod().getName().startsWith("missing")) {
            failures.add(throwable);
        } else {
            throw throwable;
        }
    };

    @Inject
    private PlexusContainer container;

    @BeforeEach
    void registerConfigurator() throws Exception {
        container.addComponent(new RecordingConfigurator(configured), ComponentConfigurator.class, "recording");
    }

    @Test
    @InjectMojo(pom = POM, goal = "test:test-plugin:0.0.1-SNAPSHOT:configured")
    @MojoParameter(name = "value", value = "configured")
    void configuratorNamedByTheDescriptorIsUsed(ConfiguredMojo mojo) {
        assertEquals(1, configured.size());
        assertTrue(configured.get(0) instanceof ConfiguredMojo);
        assertEquals("configured", mojo.getValue());
    }

    @Test
    @InjectMojo(pom = POM, goal = "test:test-plugin:0.0.1-SNAPSHOT:blank-configurator")
    @MojoParameter(name = "value", value = "blank")
    void blankConfiguratorHintFallsBackToTheBasicConfigurator(BlankConfiguratorMojo mojo) {
        assertTrue(configured.isEmpty());
        assertEquals("blank", mojo.getValue());
    }

    @Test
    @InjectMojo(pom = POM, goal = "test:test-plugin:0.0.1-SNAPSHOT:missing-configurator")
    void missingConfiguratorNamesTheHint(MissingConfiguratorMojo mojo) {
        // never reached: resolving the mojo fails, the handler records the failure, afterEach checks it
    }

    @AfterEach
    void checkFailure(TestInfo info) {
        if (!info.getTestMethod().get().getName().startsWith("missing")) {
            return;
        }
        assertFalse(failures.isEmpty(), "resolving the mojo must have failed");
        String messages = messages(failures.get(0));
        assertTrue(messages.contains("no-such-configurator"), messages);
    }

    private static String messages(Throwable t) {
        StringBuilder sb = new StringBuilder();
        for (; t != null; t = t.getCause()) {
            sb.append(t.getMessage()).append('\n');
        }
        return sb.toString();
    }

    static class RecordingConfigurator extends BasicComponentConfigurator {

        private final List<Object> configured;

        RecordingConfigurator(List<Object> configured) {
            this.configured = configured;
        }

        @Override
        public void configureComponent(
                Object component, PlexusConfiguration configuration, ExpressionEvaluator evaluator, ClassRealm realm)
                throws ComponentConfigurationException {
            configured.add(component);
            super.configureComponent(component, configuration, evaluator, realm);
        }
    }
}
