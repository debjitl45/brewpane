// Modified for Brewpane by Debjit Karmakar. See the NOTICE file.
import io.javelit.core.Jt;

public class HelloWorld {

  public static void main(String[] args) {
    Jt.title("Welcome to Brewpane! \u2615").use();
    Jt.markdown("Brewpane is an open-source Java app framework built specifically for fast app development.   "
                + "Build your next data app, back-office, internal tool, or demo with Brewpane!").use();
    Jt.markdown("""
                    ## Want to learn more?
                    - Read [how Brewpane works](https://github.com/debjitl45/brewpane#how-it-works)
                    - Look at the [examples](https://github.com/debjitl45/brewpane/tree/main/examples)
                    
                    ## Start building
                    - Create [your first app](https://github.com/debjitl45/brewpane#your-first-app)!
                    - Create [a multipage app](https://github.com/debjitl45/brewpane/tree/main/examples/multipage)!
                    
                    ## Start tinkering directly in this app! 
                    A file `HelloWorld.java` was just created with the content of this app.   
                    Open this file and add the following to the `main` method:
                    ```java
                    Jt.markdown("# Hello World!").use(); 
                    ```
                    Save your file. You will see the update right in this app!
                    
                    You can then add interactivity.
                    Here's a checkbox: 
                    ```java
                    boolean showTable = Jt.checkbox("Show table").use();
                    if (showTable) {
                      Jt.table(List.of(Map.of("Name", "Brewpane", "age", 1), Map.of("Name", "Streamlit", "age", 6))).use();
                    }
                    ```
                    """).use();
  }
}
