/*
 * Copyright © 2025 Cyril de Catheu (cdecatheu@hey.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
/* Modified for Brewpane by Debjit Karmakar. See the NOTICE file. */
package io.javelit.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.jetbrains.annotations.NotNull;

import static com.google.common.base.Preconditions.checkArgument;

public final class JtContainer {

  public static final Set<String> RESERVED_PATHS = Set.of("main", "sidebar");

  public static final JtContainer MAIN = new JtContainer("main", null, false, false, false);
  public static final JtContainer SIDEBAR = new JtContainer("sidebar", null, false, false, false);

  private final @Nonnull List<@NotNull String> path;
  private final @Nullable JtContainer parent;
  private final boolean inPlace;
  private final boolean formContainer;
  private final boolean fragmentContainer;

  private JtContainer(final @NotNull String key,
                      @Nullable JtContainer parent,
                      final boolean inPlace,
                      final boolean formContainer,
                      final boolean fragmentContainer) {
    if (key.contains(",")) {
      throw new IllegalArgumentException(
          "Container path cannot contain a comma. Please remove the comma from your key or container path.");
    }
    if (key.isEmpty()) {
      throw new IllegalArgumentException(
          "Container path cannot contain an empty string. Please remove the empty string from your key or container path.");
    }
    this.inPlace = inPlace;
    this.formContainer = formContainer;
    this.fragmentContainer = fragmentContainer;
    this.parent = parent;
    if (this.parent == null) {
      this.path = List.of(key);
    } else {
      final ArrayList<String> tempPath = new ArrayList<>(parent.path.size() + 1);
      tempPath.addAll(parent.path);
      tempPath.add(key);
      this.path = List.copyOf(tempPath);
    }
  }

  public JtContainer child(final @NotNull String key) {
    return new JtContainer(key, this, false, false, false);
  }

  public JtContainer inPlaceChild(final @NotNull String key) {
    return new JtContainer(key, this, true, false, false);
  }

  public JtContainer formChild(final @NotNull String key) {
    final String parentFormComponentKey = this.getParentFormComponentKey();
    checkArgument(parentFormComponentKey == null,
                  "Attempting to create a form with key %s in a form %s. A form cannot be embedded inside another form.",
                  key,
                  parentFormComponentKey);
    return new JtContainer(key, this, false, true, false);
  }

  public JtContainer fragmentChild(final @NotNull String key) {
    checkArgument(this.getParentFormComponentKey() == null,
                  "A fragment cannot be used inside a form, because the inputs of a form do not rerun the app. Put the form inside the fragment instead.");
    return new JtContainer(key, this, false, false, true);
  }

  @Nonnull
  List<@NotNull String> path() {
    return path;
  }


  boolean isInPlace() {
    return inPlace;
  }

  // returns null if the Container has no parent (if main or sidebar)
  @Nullable
  JtContainer parent() {
    return parent;
  }

  /**
   * Returns the closest fragment that contains this container. If this container is a fragment, returns this container.
   * Returns {@code null} if this container is not in a fragment.
   */
  @Nullable
  JtContainer getFragment() {
    for (JtContainer current = this; current != null; current = current.parent) {
      if (current.fragmentContainer) {
        return current;
      }
    }
    return null;
  }

  /**
   * Whether this container is inside the other container, at any depth. A container is not inside itself.
   */
  boolean isInside(final @Nonnull JtContainer other) {
    for (JtContainer ancestor = parent; ancestor != null; ancestor = ancestor.parent) {
      if (ancestor.equals(other)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Find the parent form component key by traversing up the container hierarchy
   * If the Container is a form, returns its own key.
   * Return {@code null} if there is no form in the parents.
   */
  @Nullable
  public String getParentFormComponentKey() {
    JtContainer current = this;
    while (current != null) {
      if (current.formContainer) {
        // Return the last element of the path (the form container's key)
        return current.path.getLast();
      }
      current = current.parent;
    }
    return null;
  }

  @SuppressWarnings("unused")
  public @Nonnull String frontendDataContainerField() {
    return String.join(",", path);
  }

  @Override
  public int hashCode() {
    return Objects.hash(path, parent, inPlace);
  }

  @Override
  public boolean equals(Object obj) {
    if (obj == this) {
      return true;
    }
    if (!(obj instanceof JtContainer other)) {
      return false;
    }
    return this.path.equals(other.path)
           && Objects.equals(this.parent, other.parent)
           && this.inPlace == other.inPlace;
  }

  @Override
  public String toString() {
    // no parent and inPlace in the string representation, it will be confusing to users
    return String.join("->", path);
  }
}
