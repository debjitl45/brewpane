/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.0
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.

import io.javelit.core.Jt;

public class App {

  public static void main(String[] args) {
    double size = Jt.slider("How tall are you ? in cm").max(220).use();
    if (size > 195) {
      Jt.text("Damn, that huge!").use();
    }
  }

  private App() {
  }
}
