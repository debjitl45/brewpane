/*
 * Copyright © 2025 Cyril de Catheu (cdecatheu@hey.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.javelit.core;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.ServiceLoader;

import ch.qos.logback.classic.spi.LogbackServiceProvider;
import org.junit.jupiter.api.Test;
import org.slf4j.spi.SLF4JServiceProvider;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Brewpane is used inside other apps, which choose their own logging library. Spring Boot does not start if it finds
 * another one before its own.
 */
class LoggingLibrariesTest {

  @Test
  void logbackIsTheOnlyLoggingLibrary() throws IOException {
    // Logback is optional: it is here for the tests and for the -all jar, the users of Brewpane do not get it
    assertThat(ServiceLoader.load(SLF4JServiceProvider.class)).hasOnlyElementsOfType(LogbackServiceProvider.class);
    // the logging libraries made for SLF4J 1. Spring Boot replaces them by their version 2, which is found as above
    assertThat(filesNamed("org/slf4j/impl/StaticLoggerBinder.class")).isEmpty();
  }

  @Test
  void commonsLoggingIsThereOnlyOnce() throws IOException {
    assertThat(filesNamed("org/apache/commons/logging/LogFactory.class")).hasSize(1);
  }

  private static List<String> filesNamed(final String name) throws IOException {
    return Collections.list(LoggingLibrariesTest.class.getClassLoader().getResources(name))
                      .stream()
                      .map(Object::toString)
                      .toList();
  }
}
