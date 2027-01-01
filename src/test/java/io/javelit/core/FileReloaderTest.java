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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FileReloaderTest {

  /**
   * Two apps have classes with the same names. Each one must run its own classes.
   */
  @Test
  void appsCompiledAtTheSameTimeKeepTheirOwnClasses(@TempDir Path tempDir) throws Exception {
    final CyclicBarrier sameTime = new CyclicBarrier(2);
    final ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      final FileReloader first = reloader(tempDir.resolve("first"), "first app");
      final FileReloader second = reloader(tempDir.resolve("second"), "second app");
      for (int i = 0; i < 4; i++) {
        final List<Future<String>> names = executor.invokeAll(List.of(compileAndRead(first, sameTime),
                                                                      compileAndRead(second, sameTime)));
        assertEquals("first app, first app", names.get(0).get());
        assertEquals("second app, second app", names.get(1).get());
      }
    } finally {
      executor.shutdownNow();
    }
  }

  @Test
  void classesInPackagesAndInnerClassesAreLoaded(@TempDir Path tempDir) throws Exception {
    final ClassLoader classLoader = reloader(tempDir, "app").reload().classLoader();

    assertEquals("names.Name$Inner", classLoader.loadClass("names.Name$Inner").getName());
    assertEquals("App$Local", classLoader.loadClass("App$Local").getName());
  }

  private static Callable<String> compileAndRead(final FileReloader reloader, final CyclicBarrier sameTime) {
    return () -> {
      sameTime.await();
      final ClassLoader classLoader = reloader.reload().classLoader();
      return classLoader.loadClass("App").getMethod("name").invoke(null)
             + ", " + classLoader.loadClass("names.Name").getMethod("name").invoke(null);
    };
  }

  private static FileReloader reloader(final Path folder, final String name) throws Exception {
    Files.createDirectories(folder.resolve("names"));
    Files.writeString(folder.resolve("names/Name.java"), """
        package names;

        public class Name {
          public static String name() {
            return new Inner().value();
          }

          static class Inner {
            String value() {
              return "%s";
            }
          }
        }
        """.formatted(name));
    final Path app = folder.resolve("App.java");
    Files.writeString(app, """
        import names.Name;

        public class App {
          record Local(String value) {}

          public static void main(String[] args) {
            Name.name();
          }

          public static String name() {
            return new Local("%s").value();
          }
        }
        """.formatted(name));
    return new FileReloader(Server.builder(app, 0).buildSystem(BuildSystem.RUNTIME));
  }
}
