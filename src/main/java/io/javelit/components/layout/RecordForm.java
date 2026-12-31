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
package io.javelit.components.layout;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import com.google.common.html.HtmlEscapers;
import io.javelit.components.input.DateInputComponent;
import io.javelit.components.input.NumberInputComponent;
import io.javelit.core.Jt;
import io.javelit.core.JtComponentBuilder;
import io.javelit.core.JtContainer;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import org.intellij.lang.annotations.Language;

import static com.google.common.base.Preconditions.checkArgument;

/**
 * A form that is built from the fields of a Java record.
 * <p>
 * This is not a new component. It reads the fields of the record with reflection, then puts existing components together:
 * a form, one input per field, and a submit button.
 */
public final class RecordForm {

  // int and Integer give the same input, except that Integer can be left empty
  private static final Map<Class<?>, Class<? extends Number>> NUMBER_TYPES = Map.of(int.class, Integer.class,
                                                                                    long.class, Long.class,
                                                                                    float.class, Float.class,
                                                                                    double.class, Double.class,
                                                                                    Integer.class, Integer.class,
                                                                                    Long.class, Long.class,
                                                                                    Float.class, Float.class,
                                                                                    Double.class, Double.class);

  private RecordForm() {
  }

  public static final class Builder<R extends Record> {
    private final Class<R> recordType;
    private final Map<String, String> labels = new HashMap<>();
    private final Map<String, String> helps = new HashMap<>();
    private @Nullable R value;
    private @Nullable String key;
    private @Language("markdown") String submitLabel = "Submit";
    private boolean clearOnSubmit;
    private boolean enterToSubmit = true;
    private boolean border = true;

    public Builder(final @Nonnull Class<R> recordType) {
      final RecordComponent[] fields = recordType.getRecordComponents();
      checkArgument(fields != null && fields.length > 0,
                    "%s must be a record with at least one field.",
                    recordType.getSimpleName());
      for (final RecordComponent field : fields) {
        checkArgument(isSupported(field),
                      "The field %s of the record %s has the type %s. Supported types: String, int, long, float, double, boolean, LocalDate, enums and lists of enums. For other types, use Jt.form() and add the inputs one by one.",
                      field.getName(),
                      recordType.getSimpleName(),
                      field.getGenericType().getTypeName());
      }
      this.recordType = recordType;
    }

    /**
     * The values to show when the form first renders, for instance to edit an existing record.
     * If this is {@code null} (default), texts are empty, numbers are 0, checkboxes are not checked, dates are today and
     * the first value of enums is selected. Numbers that can be null, such as {@code Integer}, start empty.
     */
    public Builder<R> value(final @Nullable R value) {
      this.value = value;
      return this;
    }

    /**
     * The label of a field. By default, the label is made from the name of the field: {@code firstName} gives
     * {@code First name}. Markdown is supported, see {@link io.javelit.core.Jt#markdown(String)} for more details.
     *
     * @param field the name of the field in the record
     */
    public Builder<R> label(final @Nonnull String field, final @Language("markdown") @Nonnull String label) {
      labels.put(existing(field), label);
      return this;
    }

    /**
     * A tooltip that gets displayed next to the label of a field.
     *
     * @param field the name of the field in the record
     */
    public Builder<R> help(final @Nonnull String field, final @Nonnull String help) {
      helps.put(existing(field), help);
      return this;
    }

    /**
     * The label of the submit button. Defaults to {@code Submit}.
     */
    public Builder<R> submitLabel(final @Language("markdown") @Nonnull String submitLabel) {
      this.submitLabel = submitLabel;
      return this;
    }

    /**
     * If {@code true}, all inputs are reset to their first value after the user presses the submit button. This also
     * happens if the record rejects the values. The default is {@code false}.
     */
    public Builder<R> clearOnSubmit(final boolean clearOnSubmit) {
      this.clearOnSubmit = clearOnSubmit;
      return this;
    }

    /**
     * If {@code true} (default), pressing Enter while in an input is like clicking the submit button.
     */
    public Builder<R> enterToSubmit(final boolean enterToSubmit) {
      this.enterToSubmit = enterToSubmit;
      return this;
    }

    /**
     * Whether to show a border around the form. The default is {@code true}.
     */
    public Builder<R> border(final boolean border) {
      this.border = border;
      return this;
    }

    /**
     * A string to use as the unique key for the form. This is necessary if the same record is used by several forms.
     * With the key {@code signup}, the value of the field {@code email} is in {@code Jt.componentsState()} with the key
     * {@code signup.email}.
     */
    public Builder<R> key(final @Nonnull String key) {
      this.key = key;
      return this;
    }

    /**
     * Put the form in the app, in the {@code MAIN} container.
     *
     * @return the record, only in the run that follows a click on the submit button. Else {@code null}.
     */
    public @Nullable R use() {
      return fill(formBuilder().use());
    }

    /**
     * Put the form in the app, in the provided container.
     *
     * @return the record, only in the run that follows a click on the submit button. Else {@code null}.
     */
    public @Nullable R use(final @Nonnull JtContainer container) {
      return fill(formBuilder().use(container));
    }

    private FormComponent.Builder formBuilder() {
      return Jt.form().clearOnSubmit(clearOnSubmit).enterToSubmit(enterToSubmit).border(border).key(formKey());
    }

    private @Nullable R fill(final @Nonnull JtContainer form) {
      final RecordComponent[] fields = recordType.getRecordComponents();
      final Object[] values = new Object[fields.length];
      for (int i = 0; i < fields.length; i++) {
        values[i] = addInput(fields[i], form);
      }
      // # is not allowed in the name of a field
      final boolean submitted = Jt.formSubmitButton(submitLabel).key(formKey() + "#submit").use(form);
      return submitted ? newRecord(fields, values, form) : null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private @Nullable Object addInput(final @Nonnull RecordComponent field, final @Nonnull JtContainer form) {
      final String label = labels.getOrDefault(field.getName(), readable(field.getName()));
      final String help = helps.get(field.getName());
      final Object initial = value == null ? null : read(field, value);
      final Class<?> type = field.getType();

      if (type == String.class) {
        return withKey(field, Jt.textInput(label).help(help).value(initial == null ? "" : (String) initial)).use(form);
      }
      if (NUMBER_TYPES.containsKey(type)) {
        final NumberInputComponent.Builder input = Jt.numberInput(label, NUMBER_TYPES.get(type)).help(help);
        if (initial != null || !type.isPrimitive()) {
          input.value((Number) initial);
        } // else: do not set the value, so that it starts at 0
        return withKey(field, input).use(form);
      }
      if (type == boolean.class || type == Boolean.class) {
        return withKey(field, Jt.checkbox(label).help(help).value(Boolean.TRUE.equals(initial))).use(form);
      }
      if (type == LocalDate.class) {
        final DateInputComponent.Builder input = Jt.dateInput(label).help(help);
        if (value != null) {
          // null is a valid value here: the date of the existing record is not known
          input.value((LocalDate) initial);
        } // else: do not set the value, so that it starts with today
        return withKey(field, input).use(form);
      }
      if (type.isEnum()) {
        final List<Object> constants = List.of(type.getEnumConstants());
        Integer index = 0;
        if (value != null) {
          index = initial == null ? null : constants.indexOf(initial);
        }
        return withKey(field, Jt.selectbox(label, constants).help(help).index(index).formatFunction(Builder::nameForHtml))
            .use(form);
      }
      // list of enums - the types were checked by the constructor
      final List<Object> constants = List.of(enumInList(field.getGenericType()).getEnumConstants());
      return withKey(field, Jt.multiselect(label, constants)
                              .help(help)
                              .value(initial == null ? List.of() : (List<Object>) initial)
                              .formatFunction(Builder::nameOf)).use(form);
    }

    private <V, B extends JtComponentBuilder<V, ?, B>> B withKey(final @Nonnull RecordComponent field, final @Nonnull B input) {
      input.key(formKey() + "." + field.getName());
      if (key == null) {
        // The developer did not choose a key, so the inputs must behave like inputs without a key: they forget their value
        // when they are not shown.
        input.noPersist();
      }
      return input;
    }

    private String formKey() {
      return key != null ? key : recordType.getName();
    }

    private String existing(final @Nonnull String field) {
      final List<String> names = Arrays.stream(recordType.getRecordComponents()).map(RecordComponent::getName).toList();
      checkArgument(names.contains(field),
                    "The record %s has no field %s. Fields: %s",
                    recordType.getSimpleName(),
                    field,
                    names);
      return field;
    }

    /**
     * Calls the constructor of the record. The record can check the values in its constructor: the message of an
     * IllegalArgumentException is shown in the form.
     */
    private @Nullable R newRecord(final @Nonnull RecordComponent[] fields,
                                  final @Nonnull Object[] values,
                                  final @Nonnull JtContainer form) {
      try {
        final Constructor<R> constructor = accessible(recordType.getDeclaredConstructor(
            Arrays.stream(fields).map(RecordComponent::getType).toArray(Class<?>[]::new)));
        return constructor.newInstance(values);
      } catch (InvocationTargetException e) {
        if (e.getCause() instanceof IllegalArgumentException invalid && invalid.getMessage() != null) {
          // the message may contain what the user typed
          Jt.error(HtmlEscapers.htmlEscaper().escape(invalid.getMessage())).use(form);
          return null;
        }
        throw unchecked(e);
      } catch (ReflectiveOperationException e) {
        throw new IllegalStateException("Failed to create the record " + recordType.getSimpleName(), e);
      }
    }

    private static @Nullable Object read(final @Nonnull RecordComponent field, final @Nonnull Record record) {
      try {
        return accessible(field.getAccessor()).invoke(record);
      } catch (InvocationTargetException e) {
        throw unchecked(e);
      } catch (IllegalAccessException e) {
        throw new IllegalStateException("Failed to read the field " + field.getName(), e);
      }
    }

    // records are often declared inside the class of the app, where they are not public
    private static <A extends AccessibleObject> A accessible(final @Nonnull A member) {
      member.setAccessible(true);
      return member;
    }

    // the code of the record failed: throw its own exception, it is easier to understand
    private static RuntimeException unchecked(final @Nonnull InvocationTargetException e) {
      if (e.getCause() instanceof Error error) {
        throw error;
      }
      return e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
    }

    private static String nameForHtml(final @Nullable Object constant) {
      // the options of a select box are HTML
      return HtmlEscapers.htmlEscaper().escape(nameOf(constant));
    }

    private static String nameOf(final @Nullable Object constant) {
      if (!(constant instanceof Enum<?> e)) {
        return "";
      }
      // if the developer wrote a toString(), this is the name to show
      return e.toString().equals(e.name()) ? readable(e.name()) : e.toString();
    }
  }

  // firstName -> First name, IN_PROGRESS -> In progress, homeURL -> Home URL
  static String readable(final @Nonnull String javaName) {
    final boolean isConstant = javaName.equals(javaName.toUpperCase(Locale.ROOT));
    final String[] words = isConstant ?
        javaName.toLowerCase(Locale.ROOT).split("_+", -1) :
        javaName.split("_+|(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])", -1);
    final String text = Arrays.stream(words)
                              .filter(w -> !w.isEmpty())
                              .map(w -> w.length() > 1 && w.equals(w.toUpperCase(Locale.ROOT)) ? w : w.toLowerCase(Locale.ROOT))
                              .collect(Collectors.joining(" "));
    return text.isEmpty() ? javaName : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
  }

  private static boolean isSupported(final @Nonnull RecordComponent field) {
    final Class<?> type = field.getType();
    return type == String.class
           || type == boolean.class
           || type == Boolean.class
           || type == LocalDate.class
           || type.isEnum()
           || NUMBER_TYPES.containsKey(type)
           || enumInList(field.getGenericType()) != null;
  }

  // for List<Color>, returns Color - returns null if the type is not a list of enums
  private static @Nullable Class<?> enumInList(final @Nonnull Type type) {
    if (type instanceof ParameterizedType list && list.getRawType() == List.class
        && list.getActualTypeArguments()[0] instanceof Class<?> element && element.isEnum()) {
      return element;
    }
    return null;
  }
}
