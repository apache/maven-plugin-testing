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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MojoExtensionVariablesTest {

    static class Base {
        private String inherited = "base";

        private String shadowed = "base-shadowed";
    }

    static class Derived extends Base {
        private String own = "own";

        private String shadowed = "derived-shadowed";
    }

    @Test
    void readsFieldsDeclaredInTheClassAndItsSuperclasses() throws Exception {
        Derived derived = new Derived();

        assertEquals("own", MojoExtension.getVariableValueFromObject(derived, "own"));
        assertEquals("base", MojoExtension.getVariableValueFromObject(derived, "inherited"));
    }

    @Test
    void theNearestFieldWins() throws Exception {
        Derived derived = new Derived();

        assertEquals("derived-shadowed", MojoExtension.getVariableValueFromObject(derived, "shadowed"));

        MojoExtension.setVariableValueToObject(derived, "shadowed", "changed");

        assertEquals("changed", MojoExtension.getVariableValueFromObject(derived, "shadowed"));
        assertEquals("base-shadowed", ((Base) derived).shadowed);
    }

    @Test
    void setsInheritedFields() throws Exception {
        Derived derived = new Derived();

        MojoExtension.setVariableValueToObject(derived, "inherited", "changed");

        assertEquals("changed", MojoExtension.getVariableValueFromObject(derived, "inherited"));
    }

    @Test
    void settingNullIsAllowed() throws Exception {
        Derived derived = new Derived();

        MojoExtension.setVariableValueToObject(derived, "own", null);

        assertNull(MojoExtension.getVariableValueFromObject(derived, "own"));
    }

    @Test
    void unknownFieldNamesTheFieldAndTheClass() {
        Derived derived = new Derived();

        NullPointerException read =
                assertThrows(NullPointerException.class, () -> MojoExtension.getVariableValueFromObject(derived, "x"));
        NullPointerException write = assertThrows(
                NullPointerException.class, () -> MojoExtension.setVariableValueToObject(derived, "x", "value"));

        assertTrue(read.getMessage().contains("Field x not found in " + Derived.class.getName()), read.getMessage());
        assertTrue(write.getMessage().contains("Field x not found in " + Derived.class.getName()), write.getMessage());
    }
}
