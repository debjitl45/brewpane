# Brewpane ☕

[![JitPack](https://jitpack.io/v/debjitl45/brewpane.svg)](https://jitpack.io/#debjitl45/brewpane)
[![Tests](https://github.com/debjitl45/brewpane/actions/workflows/test.yml/badge.svg?branch=main)](https://github.com/debjitl45/brewpane/actions/workflows/test.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

Build data apps and web pages in plain Java: no HTML, no JavaScript, no XML. You write the page from top to bottom,
and it runs again each time someone uses it.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="images/brewpane_dark.png">
  <img src="images/brewpane_light.png" alt="A coffee shop dashboard made with Brewpane: number tiles, a progress bar, a multi-select and a form" width="800">
</picture>

Brewpane is a fork of [Javelit](https://github.com/javelit/javelit) by Cyril de Catheu, which is inspired by
[Streamlit](https://streamlit.io/). Javelit is no longer developed. Brewpane is a separate project, and it is not made or
supported by the author of Javelit.

**On this page:** [Install](#install) · [First app](#your-first-app) · [Spring Boot](#use-it-with-spring-boot) ·
[Single file](#run-a-single-file-without-a-project) · [How it works](#how-it-works) ·
[What is new](#what-brewpane-adds-to-javelit) · [All components](#all-components) · [Put an app online](#put-an-app-online)

## Install

Brewpane needs Java 21 or later. It is published with [JitPack](https://jitpack.io/#debjitl45/brewpane).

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

The browser needs access to the internet: the pages load a few files, such as [Lit](https://lit.dev/) and the icons, from
public servers.

**Coming from Javelit?** The Java packages are still named `io.javelit`, so your app only needs the new dependency. Do not
use Brewpane and Javelit in the same project: they contain the same classes.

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

## Use it with Spring Boot

Brewpane runs next to your Spring Boot app, on its own port. The page can call your Spring beans directly, without a REST
API in between. Tested with Spring Boot 3.5 and 4.2.

```java
import io.javelit.core.Jt;
import io.javelit.core.Server;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ShopPage {

  private final PriceService prices; // one of your own beans
  private final Server server = Server.builder(this::page, 8888).build();

  ShopPage(PriceService prices) {
    this.prices = prices;
  }

  @EventListener(ApplicationReadyEvent.class)
  void start() {
    server.start();
  }

  @PreDestroy
  void stop() {
    server.stop();
  }

  private void page() {
    Jt.title("Coffee shop").use();
    int quantity = Jt.numberInput("Quantity", Integer.class).minValue(1).use();
    Jt.metric("Total", prices.total(quantity) + " €").use();
  }
}
```

> [!IMPORTANT]
> With version 1.0.0, put the Brewpane dependency **after** the Spring Boot ones in your `pom.xml`. If it comes first,
> Spring Boot finds another logging library before its own, and stops with the error
> `LoggerFactory is not a Logback LoggerContext`.

The pages of Brewpane are not protected by Spring Security, because they are served on another port. Set
`.host("127.0.0.1")` on the builder to open them only to this computer.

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

To use other libraries, add them at the top of the file: `//DEPS org.apache.commons:commons-csv:1.14.1`

## How it works

Your code runs from top to bottom, and each `.use()` adds an element to the page. When a visitor clicks or types, the code
runs again, and Brewpane changes only what is different on the page. An input returns its current value, so there is no
event code to write.

Local variables start again in each run. To keep a value:

```java
// for one visitor
if (Jt.button("Add a coffee").use()) {
  Jt.sessionState().computeInt("coffees", (key, old) -> old == null ? 1 : old + 1);
}
Jt.text("Coffees: " + Jt.sessionState().getInt("coffees", 0)).use();

// for all visitors: the slow method runs only once
int stock = Jt.cache().computeIfAbsentInt("stock", key -> loadStock());
```

Place elements in columns, in the sidebar, or in several pages:

```java
var columns = Jt.columns(2).use();
Jt.text("Left").use(columns.col(0));
Jt.text("Right").use(columns.col(1));
Jt.text("On the side").use(Jt.SIDEBAR);

var page = Jt.navigation(
    Jt.page("/shop", Shop::page).title("Shop").icon("☕").home(),
    Jt.page("/about", () -> Jt.text("About us").use()).title("About")
).use();
page.run();
```

## What Brewpane adds to Javelit

**A form from a Java record.** Each field becomes an input. To check the values, throw an `IllegalArgumentException` in the
record: its message is shown in the form. The fields can be texts, numbers, booleans, dates (`LocalDate`), enums and lists
of enums. [Example](examples/form/RecordFormExample.java)

```java
record Task(String title, Priority priority, LocalDate dueDate) {
  Task {
    if (title.isBlank()) {
      throw new IllegalArgumentException("Give a title to the task.");
    }
  }
}

Task task = Jt.form(Task.class).submitLabel("Add the task").use(); // null until the button is clicked
```

**Fragments.** A part of the page that runs again alone, when the rest of the page is slow.
[Example](examples/FragmentExample.java)

```java
Jt.fragment(() -> {
  int size = Jt.slider("Size").use().intValue();
  Jt.text("Size: " + size).use();
}).use();
```

**Multi-select, number tile and progress bar.** [Example 1](examples/MultiSelectExample.java),
[example 2](examples/ProgressAndMetricExample.java)

```java
List<String> colors = Jt.multiselect("Colors", List.of("Red", "Green", "Blue")).maxSelections(2).use();
Jt.metric("Revenue", "1,200 €").delta("8%").border(true).use();
Jt.progress(0.35).text("Disk space").use();
```

**Dark mode.** Visitors choose it in the menu of the page, in *Settings*: light, dark, or the same as their device.

**Components that keep their place.** When an element is added or removed, the elements below it keep what the visitor typed.

**Fixes**, among others:
- charts use the theme that you choose
- a radio or a select box keeps its choice when it is drawn again
- a click on the label of a checkbox or a toggle works
- two apps that start at the same time do not mix their classes
- the audio input and the number input wait for the files that they load from the internet

The [pull requests](https://github.com/debjitl45/brewpane/pulls?q=is%3Apr) describe the changes in detail.

## All components

| Kind | Components |
|---|---|
| **Text** | `title` `header` `subheader` `text` `markdown` `code` `html` `divider` |
| **Inputs** | `button` `checkbox` `toggle` `radio` `selectbox` `multiselect` `slider` `numberInput` `textInput` `textArea` `dateInput` `fileUploader` `audioInput` |
| **Data** | `table` `metric` `echarts` |
| **Media** | `image` `audio` `pdf` |
| **Messages** | `info` `success` `warning` `error` `progress` |
| **Layout** | `columns` `tabs` `expander` `popover` `container` `empty` `form` `fragment` `Jt.SIDEBAR` |
| **Pages** | `navigation` `page` `pageLink` `switchPage` |

All of them are in the class `Jt`: `Jt.title("Hello").use()`. The [examples](examples) show how to use them.

## Put an app online

| On the builder | On the command line | Use |
|---|---|---|
| `Server.builder(app, 8888)` | `--port 8888` | Port of the page. On the command line, the default is 8080 |
| `.host("127.0.0.1")` | `--host 127.0.0.1` | Open the page only to this computer. By default, other computers can open it |
| `.basePath("/shop")` | `--base-path /shop` | The app is behind a proxy, at this path |
| `.devMode(false)` | `--no-dev-mode` | Never show error details and "Clear cache". Use it when a proxy runs on the same computer as the app |

To check that an app is alive, call `/_/health`. To check that it is ready for visitors, call `/_/ready`.

`java -jar brewpane-all.jar run`, without a file, lists all options.

## Learn more

- [Examples](examples): small apps for most components, and bigger ones such as a chat, a login and a map
- [Jt.java](src/main/java/io/javelit/core/Jt.java): the documentation of each component and its options. Your IDE shows it too
- [Development notes](DEVELOPMENT.md): build the project, run the tests, release a version

Fixed a bug? Open a [pull request](https://github.com/debjitl45/brewpane/pulls) here, not in the Javelit repository.

## License

[Apache License 2.0](LICENSE), like Javelit. The [NOTICE](NOTICE) file credits the original author and lists the changes.
