

/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.0
// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.

import java.util.function.Consumer;

import io.javelit.core.Jt;

public class Callbacks {
  public static void main(String[] args) {

    Jt.text("Written first ? ").use();

    final Consumer<Boolean> clickCallback = valueBeforeEvent -> {
      Jt.text("Written before, because executed by a callback, before everything else.").use();
      Jt.text("Old button value: " + valueBeforeEvent.toString()).use();
      final Boolean valueAfterEvent = Jt.componentsState().getBoolean("buttonKey");
      Jt.text("New button value: " + valueAfterEvent.toString()).use();
    };

    if (Jt.button("Click Me!").key("buttonKey").onClick(clickCallback).use()) {
      Jt.text("The button was clicked").use();
    }
  }
}
