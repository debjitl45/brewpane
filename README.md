# Brewpane ☕

Build data apps and web pages in plain Java: no HTML, no JavaScript, no XML. You write the page from top to bottom,
and it runs again each time someone uses it.

Brewpane is a fork of [Javelit](https://github.com/javelit/javelit) by Cyril de Catheu, which is inspired by
[Streamlit](https://streamlit.io/). Javelit is no longer developed. Brewpane is a separate project, and it is not made or
supported by the author of Javelit.

## What Brewpane adds to Javelit

| Feature | Code |
|---|---|
| Pick several options | `Jt.multiselect("Colors", List.of("Red", "Blue")).use()` |
| Progress bar | `Jt.progress(0.35).text("Disk space").use()` |
| Number tile with its change | `Jt.metric("Revenue", 1200).delta("8%").use()` |
| Form made from a Java record | `Order order = Jt.form(Order.class).use()` |
| Rerun only a part of the page | `Jt.fragment(() -> { ... }).use()` |
| Dark mode | in the settings of the page |
| Components keep their state when others are added or removed above them | automatic |

It also fixes several bugs of Javelit. The [pull requests](https://github.com/debjitl45/brewpane/pulls?q=is%3Apr)
describe them.

## Install

Brewpane needs Java 21 or later. It is published with [JitPack](https://jitpack.io/#debjitl45/brewpane).

The browser needs access to the internet: the pages load a few files, such as [Lit](https://lit.dev/) and the icons, from
public servers.

**Maven**
```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependencies>
  <dependency>
    <groupId>com.github.debjitl45</groupId>
    <artifactId>brewpane</artifactId>
    <version>1.0.0</version>
  </dependency>
</dependencies>
```

**Gradle**
```groovy
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.debjitl45:brewpane:1.0.0'
}
```

The Java packages are still named `io.javelit`, so apps written for Javelit only need the new dependency. Do not use
Brewpane and Javelit in the same project: they contain the same classes.

## Your first app

```java
import io.javelit.core.Jt;
import io.javelit.core.Server;

public class Shop {

  record Order(String customer, int quantity, boolean express) {
  }

  public static void main(String[] args) {
    Server.builder(Shop::page, 8888).build().start();
  }

  static void page() {
    Jt.title("Coffee shop").use();

    Order order = Jt.form(Order.class).submitLabel("Order").use();
    if (order != null) {
      int total = order.quantity() * 3 + (order.express() ? 5 : 0);
      Jt.metric("Total for " + order.customer(), total + " €").use();
    }
  }
}
```

Run it, then open http://localhost:8888.

## Run a single file, without a project

Download the jar that contains everything:
```bash
curl -L -o brewpane-all.jar https://jitpack.io/com/github/debjitl45/brewpane/1.0.0/brewpane-1.0.0-all.jar
```

Keep `-all.jar` at the end of the name: Brewpane uses it to know that it runs without a project.

Create `App.java`:
```java
import io.javelit.core.Jt;

public class App {
  public static void main(String[] args) {
    int x = Jt.slider("Select a value").use().intValue();
    Jt.markdown("## `%s` squared is `%s`".formatted(x, x * x)).use();
  }
}
```

Run it. The page is updated when you save the file:
```bash
java -jar brewpane-all.jar run App.java
```

<img src="images/demo_2_squared.gif" alt="An app that shows the square of the value of a slider" height=200>

## Learn more

- [Examples](examples) in this repository
- [Documentation of Javelit](https://docs.javelit.io/): the basics are the same. It does not describe what Brewpane adds.
- [Development notes](DEVELOPMENT.md)

Found a bug? Open an [issue](https://github.com/debjitl45/brewpane/issues) here, not in the Javelit repository.

## License

[Apache License 2.0](LICENSE), like Javelit. The [NOTICE](NOTICE) file credits the original author and lists the changes.
