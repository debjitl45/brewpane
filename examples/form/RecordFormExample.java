/// usr/bin/env jbang "$0" "$@" ; exit $?
//REPOS mavencentral,jitpack
//DEPS com.github.debjitl45:brewpane:1.0.0


import java.time.LocalDate;
import java.util.List;

import io.javelit.core.Jt;

public class RecordFormExample {

  enum Priority {
    LOW, NORMAL, HIGH
  }

  enum Tag {
    BUG, FEATURE, DOCUMENTATION
  }

  record Task(String title, Priority priority, List<Tag> tags, LocalDate dueDate, double hours, boolean urgent) {
    // the record checks its own values: the message is shown in the form
    Task {
      if (title.isBlank()) {
        throw new IllegalArgumentException("Give a title to the task.");
      }
    }
  }

  public static void main(String[] args) {
    Jt.title("Form from a record").use();

    Task task = Jt.form(Task.class)
                  .label("hours", "Estimate, in hours")
                  .help("urgent", "Urgent tasks are at the top of the list")
                  .submitLabel("Add the task")
                  .use();

    if (task != null) {
      Jt.success("Added: " + task).use();
    }

    // to edit a record that exists, give it to the form
    Jt.subheader("Edit a task").use();
    Task existing = new Task("Write the docs", Priority.HIGH, List.of(Tag.DOCUMENTATION), LocalDate.of(2027, 1, 15), 1.5, true);
    Task edited = Jt.form(Task.class).key("edit").value(existing).submitLabel("Save").use();
    if (edited != null) {
      Jt.success("Saved: " + edited).use();
    }
  }
}
