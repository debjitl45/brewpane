/// usr/bin/env jbang "$0" "$@" ; exit $?

//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.0
//DEPS ch.qos.logback:logback-classic:1.5.19
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.

import java.nio.file.Path;

import io.javelit.core.Server;

// run with jbang App.java
// javelit hot-reload available
public class App {

  public static void main(String[] args) {
    int port = 8888;
    var server = Server.builder(Path.of("WebApp.java"), port).build();

    // start the server - this is non-blocking, user thread
    server.start();
  }
}
