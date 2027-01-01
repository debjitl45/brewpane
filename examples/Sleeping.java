/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.1
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.

import io.javelit.core.Jt;

public class Sleeping {
  public static void main(String[] args) throws InterruptedException {

    for (int i = 0; i < 10; i++) {
      Jt.text("Let me sleep for 1 sec").use();
      Thread.sleep(1000);
    }
  }
}
