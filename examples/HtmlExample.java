/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.1
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.

import io.javelit.core.Jt;

public class HtmlExample {
  public static void main(String[] args) {
    Jt.html("<h2>Hello HTML</h2><p>This is a <strong>test</strong>!</p>").use();
  }
}
