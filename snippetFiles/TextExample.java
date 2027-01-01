/// usr/bin/env jbang "$0" "$@" ; exit $?
//DEPS io.github.debjitl45:brewpane:1.0.2
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.

import io.javelit.core.Jt;

public class TextExample {

  public static void main(String[] args) {
    Jt.text("Hello, World!").use();
    Jt.text("This is a simple text example.").use();
  }
}
