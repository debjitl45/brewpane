/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.1
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.


import io.javelit.core.Jt;

public class ExpanderExample {

  public static void main(String[] args) throws InterruptedException {
    final var expanderC = Jt.expander("See explanation").use();
    Jt.title("THE EXPLANATION TITLE").use(expanderC);
    Jt.text("Ita fac, no way: Vindica te tibi, et tempus. Lorem ipsum.").use(expanderC);
  }
}
