package com.example.petstore.contract.support;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Reads rendered pages the way a browser user sees them: their text, their links and their forms
 * (T-CT-BASE addendum, design-spec §13). JDK only; a minimal reader, not a general HTML parser.
 */
public final class Pages {

  private static final Pattern FORM =
      Pattern.compile("<form\\b[^>]*>.*?</form>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
  private static final Pattern WHITESPACE = Pattern.compile("\\s+");
  private static final Pattern SELECT =
      Pattern.compile("<select\\b[^>]*>.*?</select>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

  /** A link: its path (no query) and its decoded query parameters (first value of each). */
  public record Link(String path, Map<String, String> params) {}

  /**
   * A form: lower-case method ({@code get} by default), action path (no query), and its fields: the
   * action's query parameters, then each named {@code input}, {@code button}, {@code select} or
   * {@code textarea} (first value of each name).
   */
  public record Form(String method, String action, Map<String, String> fields) {}

  private Pages() {}

  /** A response body as UTF-8. */
  public static String body(MvcResult result) throws UnsupportedEncodingException {
    return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
  }

  /**
   * The markup with character references decoded and whitespace runs collapsed to one space, so a
   * legacy text (whitespace collapsed as rendered) can be found with {@code contains}.
   */
  public static String text(String html) {
    return WHITESPACE.matcher(HtmlTags.decode(html)).replaceAll(" ");
  }

  /**
   * Asserts the response is {@code text/html} with charset UTF-8 in its {@code Content-Type}, and
   * returns the body decoded from its bytes as UTF-8 (FR-20).
   */
  public static String utf8Html(MockHttpServletResponse response) {
    String contentType = response.getHeader("Content-Type");
    if (contentType == null) {
      throw new AssertionError("No Content-Type header");
    }
    MediaType type = MediaType.parseMediaType(contentType);
    if (!type.equalsTypeAndSubtype(MediaType.TEXT_HTML)
        || !StandardCharsets.UTF_8.equals(type.getCharset())) {
      throw new AssertionError("Not UTF-8 HTML: Content-Type " + contentType);
    }
    return new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
  }

  /** The {@code <a href>} links whose path ends with {@code pathSuffix}, in document order. */
  public static List<Link> links(String html, String pathSuffix) {
    List<Link> links = new ArrayList<>();
    for (HtmlTags.Tag tag : HtmlTags.startTags(html)) {
      if (tag.name().equals("a")) {
        tag.attribute("href")
            .map(Pages::toLink)
            .filter(link -> link.path().endsWith(pathSuffix))
            .ifPresent(links::add);
      }
    }
    return links;
  }

  /** The forms of the page, in document order. */
  public static List<Form> forms(String html) {
    List<Form> forms = new ArrayList<>();
    Matcher form = FORM.matcher(html);
    while (form.find()) {
      List<HtmlTags.Tag> tags = HtmlTags.startTags(form.group());
      HtmlTags.Tag open = tags.get(0);
      Link action = toLink(open.attribute("action").orElse(""));
      Map<String, String> fields = new LinkedHashMap<>(action.params());
      for (HtmlTags.Tag tag : tags.subList(1, tags.size())) {
        if (List.of("input", "button", "select", "textarea").contains(tag.name())) {
          tag.attribute("name")
              .ifPresent(name -> fields.putIfAbsent(name, tag.attribute("value").orElse("")));
        }
      }
      String method = open.attribute("method").orElse("get").toLowerCase(Locale.ROOT);
      forms.add(new Form(method, action.path(), Collections.unmodifiableMap(fields)));
    }
    return forms;
  }

  /** The option values of the {@code <select name=...>}, in order; empty if there is none. */
  public static List<String> options(String html, String name) {
    return selectOptions(html, name).stream()
        .map(tag -> tag.attribute("value").orElse(""))
        .toList();
  }

  /** The value of the option marked {@code selected} in the named select, if any. */
  public static Optional<String> selected(String html, String name) {
    return selectOptions(html, name).stream()
        .filter(tag -> tag.has("selected"))
        .map(tag -> tag.attribute("value").orElse(""))
        .findFirst();
  }

  private static List<HtmlTags.Tag> selectOptions(String html, String name) {
    Matcher select = SELECT.matcher(html);
    while (select.find()) {
      List<HtmlTags.Tag> tags = HtmlTags.startTags(select.group());
      if (tags.get(0).attribute("name").filter(name::equals).isPresent()) {
        return tags.stream().filter(tag -> tag.name().equals("option")).toList();
      }
    }
    return List.of();
  }

  private static Link toLink(String href) {
    int query = href.indexOf('?');
    String path = query < 0 ? href : href.substring(0, query);
    Map<String, String> params = new LinkedHashMap<>();
    if (query >= 0) {
      for (String pair : href.substring(query + 1).split("&")) {
        if (pair.isEmpty()) {
          continue;
        }
        int eq = pair.indexOf('=');
        String name = decode(eq < 0 ? pair : pair.substring(0, eq));
        String value = eq < 0 ? "" : decode(pair.substring(eq + 1));
        params.putIfAbsent(name, value);
      }
    }
    return new Link(path, Collections.unmodifiableMap(params));
  }

  private static String decode(String value) {
    return URLDecoder.decode(value, StandardCharsets.UTF_8);
  }
}
