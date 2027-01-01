

/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.0
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.

import io.javelit.core.Jt;
import model.Car;
import model.Owner;

public class Test {

  public static void main(String[] args) throws InterruptedException {
    Jt.title(String.valueOf(Car.BLUE)).use();
    Jt.title(String.valueOf(Owner.ME)).use();
    Jt.error("some error").use();
  }
}
