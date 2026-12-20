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

import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoParameter;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.plugin.MojoExecution;
import org.codehaus.plexus.util.xml.Xpp3Dom;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@MojoTest
public class ExecutionConfigurationTest {

    @Inject
    private MojoExecution mojoExecution;

    @Test
    @InjectMojo(pom = "<project></project>", goal = "test:test-plugin:0.0.1-SNAPSHOT:parameters")
    @MojoParameter(name = "plain", value = "from-test")
    void executionCarriesTheFinalConfiguration(ParametersMojo mojo) {
        Xpp3Dom configuration = mojoExecution.getConfiguration();

        assertNotNull(configuration);
        assertEquals("from-test", configuration.getChild("plain").getValue());
        assertEquals("from-test", mojo.getPlain());
    }
}
