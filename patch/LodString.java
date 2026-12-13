package legend.game.types;

import legend.core.GameEngine;
import legend.core.platform.input.InputCodepoints;
import legend.game.modding.coremod.CoreMod;
import legend.game.scripting.Param;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class LodString {
  private static final Logger LOGGER = LogManager.getFormatterLogger(LodString.class);
  private static final AtomicInteger missLogCount = new AtomicInteger(0);
  private final int[] chars;
  private static volatile Map<String, int[]> dialoguesEsExact;
  private static volatile Map<String, int[]> dialoguesEsNorm;

  public LodString(final int length) {
    this.chars = new int[length];
  }

  public LodString(final int[] chars) {
    this.chars = chars;
  }

  public LodString(final String text) {
    this(text.length() + 1);
    this.set(text);
  }

  public static LodString fromParam(final Param param) {
    int charCount = 0;
    for(int paramIndex = 0; ; paramIndex++) {
      final Param p = param.array(paramIndex);

      charCount++;
      if((p.get() & 0xffff) == 0xa0ff) {
        break;
      }

      charCount++;
      if((p.get() >>> 16 & 0xffff) == 0xa0ff) {
        break;
      }
    }

    final int[] chars = new int[charCount];
    for(int charIndex = 0; charIndex < charCount; charIndex++) {
      final Param p = param.array(charIndex / 2);
      chars[charIndex] = p.get() >>> ((charIndex & 1) * 16) & 0xffff;
    }

    if(isSpanishActive()) {
      ensureDialoguesLoaded();
      final String exactKey = encodeLookupKey(chars);
      final int[] exactMatch = dialoguesEsExact.get(exactKey);
      if(exactMatch != null && (!hasNewline(chars) || hasNewline(exactMatch))) {
        return new LodString(exactMatch);
      }

      final String normKey = normalizeKey(exactKey);
      if(!normKey.isEmpty()) {
        final int[] normMatch = dialoguesEsNorm.get(normKey);
        if(normMatch != null && (!hasNewline(chars) || hasNewline(normMatch))) {
          final int prefixLen = getLeadingControlPrefixLength(chars);
          if(prefixLen == 0) {
            return new LodString(normMatch);
          }
          final int[] combined = new int[prefixLen + normMatch.length];
          System.arraycopy(chars, 0, combined, 0, prefixLen);
          System.arraycopy(normMatch, 0, combined, prefixLen, normMatch.length);
          return new LodString(combined);
        }
      }

      // Fallback: if string is "<Speaker>\n<body>", try translating <body> while keeping "<Speaker>\n"
      int nlIdx = -1;
      for(int i = 0; i < Math.min(chars.length - 1, 32); i++) {
        if(chars[i] == 0xa1ff) {
          nlIdx = i;
          break;
        }
      }
      if(nlIdx > 0 && nlIdx + 1 < chars.length) {
        final int[] body = new int[chars.length - nlIdx - 1];
        System.arraycopy(chars, nlIdx + 1, body, 0, body.length);
        final String bodyNorm = normalizeKey(encodeLookupKey(body));
        if(!bodyNorm.isEmpty()) {
          final int[] bodyMatch = dialoguesEsNorm.get(bodyNorm);
          if(bodyMatch != null) {
            final int[] combined = new int[nlIdx + 1 + bodyMatch.length];
            System.arraycopy(chars, 0, combined, 0, nlIdx + 1);
            System.arraycopy(bodyMatch, 0, combined, nlIdx + 1, bodyMatch.length);
            return new LodString(combined);
          }
        }
      }

      if(missLogCount.getAndIncrement() < 200) {
        final StringBuilder hexSb = new StringBuilder();
        for(int i = 0; i < Math.min(40, chars.length); i++) {
          if(i > 0) hexSb.append(' ');
          hexSb.append(String.format("%04x", chars[i]));
        }
        LOGGER.info("ES-LOOKUP MISS len=%d hex=[%s] key=[%s] norm=[%s]",
            chars.length, hexSb, exactKey.replace("\n", "\\n"), normKey.replace("\n", "\\n"));
      }
    }

    return new LodString(chars);
  }

  private static boolean hasNewline(final int[] arr) {
    for(final int code : arr) {
      if(code == 0xa1ff) {
        return true;
      }
    }
    return false;
  }

  private static boolean isControlCode(final int code) {
    return code != 0xa0ff && code != 0xa1ff && (code & 0xff00) != 0;
  }

  private static int getLeadingControlPrefixLength(final int[] chars) {
    int idx = 0;
    while(idx < chars.length) {
      final int code = chars[idx];
      if(!isControlCode(code)) {
        break;
      }
      idx++;
      if((code == 0xa5ff || code == 0xa7ff || code == 0xa8ff || code == 0xa9ff) && idx < chars.length && chars[idx] != 0xa0ff) {
        idx++;
      }
    }
    return idx;
  }

  private static boolean isSpanishActive() {
    try {
      if(GameEngine.CONFIG == null || CoreMod.LANGUAGE_CONFIG == null) {
        return false;
      }
      final Locale locale = GameEngine.CONFIG.getConfig(CoreMod.LANGUAGE_CONFIG.get());
      return locale != null && "es".equals(locale.getLanguage());
    } catch(final Throwable ignored) {
      return false;
    }
  }

  private static void ensureDialoguesLoaded() {
    if(dialoguesEsExact != null) {
      return;
    }
    synchronized(LodString.class) {
      if(dialoguesEsExact != null) {
        return;
      }
      final Map<String, int[]> exact = new HashMap<>();
      final Map<String, int[]> norm = new HashMap<>();
      final Path path = Path.of("lang", "dialogues.es.tsv");
      if(Files.isRegularFile(path)) {
        try {
          for(final String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            if(line.isEmpty()) {
              continue;
            }
            final int tab = line.indexOf('\t');
            if(tab <= 0) {
              continue;
            }
            final String key = unescape(line.substring(0, tab));
            final String val = unescape(line.substring(tab + 1));
            final int[] encodedVal = encodeSpanishString(val);
            exact.putIfAbsent(key, encodedVal);

            final String nk = normalizeKey(key);
            if(!nk.isEmpty()) {
              norm.putIfAbsent(nk, encodedVal);
            }

            final String strippedKey = stripLeadingSpeakerJunk(key);
            if(!strippedKey.equals(key)) {
              final String strippedVal = stripLeadingSpeakerJunk(val);
              final String snk = normalizeKey(strippedKey);
              if(!snk.isEmpty()) {
                norm.putIfAbsent(snk, encodeSpanishString(strippedVal));
              }
            }
          }
          LOGGER.info("Loaded %d Spanish dialogues from %s", exact.size(), path);
        } catch(final IOException e) {
          LOGGER.warn("Failed to load Spanish dialogues from %s", path, e);
        }
      }
      dialoguesEsNorm = norm;
      dialoguesEsExact = exact;
    }
  }

  private static String stripLeadingSpeakerJunk(final String s) {
    if(s.startsWith("{")) {
      return s;
    }
    final int nl = s.indexOf('\n');
    if(nl <= 0) {
      return s;
    }
    int firstLetter = -1;
    for(int i = 0; i < nl; i++) {
      final char ch = s.charAt(i);
      if(ch == '{') {
        return s.substring(i);
      }
      if(Character.isLetter(ch)) {
        firstLetter = i;
        break;
      }
    }
    if(firstLetter > 0) {
      return s.substring(firstLetter);
    }
    return s;
  }

  private static String normalizeKey(final String s) {
    final StringBuilder sb = new StringBuilder(s.length());
    boolean lastSpace = false;
    for(int i = 0; i < s.length(); i++) {
      final char ch = s.charAt(i);
      if(ch == '{' && i + 5 < s.length() && s.charAt(i + 5) == '}') {
        i += 5;
        continue;
      }
      if(ch == ' ' || ch == '\t') {
        if(!lastSpace && sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') {
          sb.append(' ');
          lastSpace = true;
        }
      } else if(ch == '\n') {
        while(sb.length() > 0 && sb.charAt(sb.length() - 1) == ' ') {
          sb.setLength(sb.length() - 1);
        }
        sb.append('\n');
        lastSpace = false;
      } else {
        sb.append(ch);
        lastSpace = false;
      }
    }
    return sb.toString().trim();
  }

  private static String encodeLookupKey(final int[] chars) {
    final StringBuilder sb = new StringBuilder();
    for(final int code : chars) {
      if(code == 0xa0ff || code == 0xffff) {
        break;
      }
      if(code == 0xa1ff) {
        sb.append('\n');
      } else if(isControlCode(code)) {
        sb.append(String.format("{%04x}", code));
      } else {
        sb.append(fromLodChar(code));
      }
    }
    return sb.toString();
  }

  private static int[] encodeSpanishString(final String text) {
    final List<Integer> codes = new ArrayList<>(text.length() + 1);
    for(int i = 0; i < text.length(); i++) {
      final char ch = text.charAt(i);
      if(ch == '\r') {
        continue;
      }
      if(ch == '{' && i + 5 < text.length() && text.charAt(i + 5) == '}') {
        final String hex = text.substring(i + 1, i + 5);
        try {
          codes.add(Integer.parseInt(hex, 16));
          i += 5;
          continue;
        } catch(final NumberFormatException ignored) {
          // Fall through and treat as normal character
        }
      }
      codes.add(toLodChar(ch));
    }
    codes.add(0xa0ff);
    final int[] arr = new int[codes.size()];
    for(int i = 0; i < codes.size(); i++) {
      arr[i] = codes.get(i);
    }
    return arr;
  }

  private static String unescape(final String s) {
    final StringBuilder sb = new StringBuilder(s.length());
    for(int i = 0; i < s.length(); i++) {
      final char c = s.charAt(i);
      if(c == '\\' && i + 1 < s.length()) {
        final char next = s.charAt(++i);
        switch(next) {
          case 'n' -> sb.append('\n');
          case 't' -> sb.append('\t');
          case '\\' -> sb.append('\\');
          default -> {
            sb.append('\\');
            sb.append(next);
          }
        }
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }

  public String get() {
    final StringBuilder sb = new StringBuilder();

    for(int i = 0; i < (this.chars != null ? this.chars.length : 500); i++) {
      final int c = this.charAt(i);

      if(c == 0xa0ff || c == 0xffff) {
        break;
      }

      sb.append(fromLodChar(c));
    }

    return sb.toString();
  }

  public int charAt(final int index) {
    if(index >= this.chars.length) {
      throw new IndexOutOfBoundsException("Index %d out of bounds for length %d".formatted(index, this.chars.length));
    }

    return this.chars[index];
  }

  public void charAt(final int index, final int c) {
    this.chars[index] = c;
  }

  public void set(final String text) {
    int usedChars = 0;
    for(int i = 0; i < text.length(); i++) {
      if(text.charAt(i) == '\r') {
        continue;
      }

      this.charAt(usedChars, toLodChar(text.charAt(i)));

      usedChars++;
    }

    this.charAt(usedChars, 0xa0ff);
  }

  public LodString slice(final int index, final int length) {
    final LodString str = new LodString(length);

    for(int i = 0; i < length; i++) {
      str.charAt(i, this.charAt(index + i));
    }

    return str;
  }

  public LodString slice(final int index) {
    return this.slice(index, this.chars.length - index);
  }

  public int length() {
    if(this.chars == null) {
      throw new IllegalStateException("Can only get length of stack LodStrings");
    }

    return this.chars.length - 1;
  }

  public static int toLodChar(final char chr) {
    if((chr & 0xff00) == InputCodepoints.TEXTBOX_INPUT_ACTION) {
      return chr;
    }

    return switch(chr) {
      case ' ' -> 0x00;
      case ',' -> 0x01;
      case '.' -> 0x02;
      case '·' -> 0x03;
      case ':' -> 0x04;
      case '?' -> 0x05;
      case '!' -> 0x06;
      case '_' -> 0x07;
      case '/' -> 0x08;
      case '\'' -> 0x09;
      case '"' -> 0x0a;
      case '(' -> 0x0b;
      case ')' -> 0x0c;
      case '-' -> 0x0d;
      case '`' -> 0x0e;
      case '%' -> 0x0f;
      case '&' -> 0x10;
      case '*' -> 0x11;
      case '@' -> 0x12;
      case '+' -> 0x13;
      case '~' -> 0x14;
      case '0' -> 0x15;
      case '1' -> 0x16;
      case '2' -> 0x17;
      case '3' -> 0x18;
      case '4' -> 0x19;
      case '5' -> 0x1a;
      case '6' -> 0x1b;
      case '7' -> 0x1c;
      case '8' -> 0x1d;
      case '9' -> 0x1e;
      case 'A' -> 0x1f;
      case 'B' -> 0x20;
      case 'C' -> 0x21;
      case 'D' -> 0x22;
      case 'E' -> 0x23;
      case 'F' -> 0x24;
      case 'G' -> 0x25;
      case 'H' -> 0x26;
      case 'I' -> 0x27;
      case 'J' -> 0x28;
      case 'K' -> 0x29;
      case 'L' -> 0x2a;
      case 'M' -> 0x2b;
      case 'N' -> 0x2c;
      case 'O' -> 0x2d;
      case 'P' -> 0x2e;
      case 'Q' -> 0x2f;
      case 'R' -> 0x30;
      case 'S' -> 0x31;
      case 'T' -> 0x32;
      case 'U' -> 0x33;
      case 'V' -> 0x34;
      case 'W' -> 0x35;
      case 'X' -> 0x36;
      case 'Y' -> 0x37;
      case 'Z' -> 0x38;
      case 'a' -> 0x39;
      case 'b' -> 0x3a;
      case 'c' -> 0x3b;
      case 'd' -> 0x3c;
      case 'e' -> 0x3d;
      case 'f' -> 0x3e;
      case 'g' -> 0x3f;
      case 'h' -> 0x40;
      case 'i' -> 0x41;
      case 'j' -> 0x42;
      case 'k' -> 0x43;
      case 'l' -> 0x44;
      case 'm' -> 0x45;
      case 'n' -> 0x46;
      case 'o' -> 0x47;
      case 'p' -> 0x48;
      case 'q' -> 0x49;
      case 'r' -> 0x4a;
      case 's' -> 0x4b;
      case 't' -> 0x4c;
      case 'u' -> 0x4d;
      case 'v' -> 0x4e;
      case 'w' -> 0x4f;
      case 'x' -> 0x50;
      case 'y' -> 0x51;
      case 'z' -> 0x52;
      case '[' -> 0x53;
      case ']' -> 0x54;
      case ';' -> 0x55;
      case '□' -> 0x56;
      case 'á' -> 0x57;
      case 'é' -> 0x58;
      case 'í' -> 0x59;
      case 'ó' -> 0x5a;
      case 'ú' -> 0x5b;
      case 'ñ' -> 0x5c;
      case 'ü' -> 0x5d;
      case '¿' -> 0x5e;
      case '¡' -> 0x5f;
      case 'Á' -> 0x60;
      case 'É' -> 0x61;
      case 'Í' -> 0x62;
      case 'Ó' -> 0x63;
      case 'Ú' -> 0x64;
      case 'Ñ' -> 0x65;
      case 'Ü' -> 0x66;
      case '\n' -> 0xa1ff;
      default -> 0x05;
    };
  }

  public static char fromLodChar(final int lodChar) {
    if((lodChar & 0xff00) == InputCodepoints.TEXTBOX_INPUT_ACTION) {
      return (char)lodChar;
    }

    return switch(lodChar) {
      case 0x00 -> ' ';
      case 0x01 -> ',';
      case 0x02 -> '.';
      case 0x03 -> '·';
      case 0x04 -> ':';
      case 0x05 -> '?';
      case 0x06 -> '!';
      case 0x07 -> '_';
      case 0x08 -> '/';
      case 0x09 -> '\'';
      case 0x0a -> '"';
      case 0x0b -> '(';
      case 0x0c -> ')';
      case 0x0d -> '-';
      case 0x0e -> '`';
      case 0x0f -> '%';
      case 0x10 -> '&';
      case 0x11 -> '*';
      case 0x12 -> '@';
      case 0x13 -> '+';
      case 0x14 -> '~';
      case 0x15 -> '0';
      case 0x16 -> '1';
      case 0x17 -> '2';
      case 0x18 -> '3';
      case 0x19 -> '4';
      case 0x1a -> '5';
      case 0x1b -> '6';
      case 0x1c -> '7';
      case 0x1d -> '8';
      case 0x1e -> '9';
      case 0x1f -> 'A';
      case 0x20 -> 'B';
      case 0x21 -> 'C';
      case 0x22 -> 'D';
      case 0x23 -> 'E';
      case 0x24 -> 'F';
      case 0x25 -> 'G';
      case 0x26 -> 'H';
      case 0x27 -> 'I';
      case 0x28 -> 'J';
      case 0x29 -> 'K';
      case 0x2a -> 'L';
      case 0x2b -> 'M';
      case 0x2c -> 'N';
      case 0x2d -> 'O';
      case 0x2e -> 'P';
      case 0x2f -> 'Q';
      case 0x30 -> 'R';
      case 0x31 -> 'S';
      case 0x32 -> 'T';
      case 0x33 -> 'U';
      case 0x34 -> 'V';
      case 0x35 -> 'W';
      case 0x36 -> 'X';
      case 0x37 -> 'Y';
      case 0x38 -> 'Z';
      case 0x39 -> 'a';
      case 0x3a -> 'b';
      case 0x3b -> 'c';
      case 0x3c -> 'd';
      case 0x3d -> 'e';
      case 0x3e -> 'f';
      case 0x3f -> 'g';
      case 0x40 -> 'h';
      case 0x41 -> 'i';
      case 0x42 -> 'j';
      case 0x43 -> 'k';
      case 0x44 -> 'l';
      case 0x45 -> 'm';
      case 0x46 -> 'n';
      case 0x47 -> 'o';
      case 0x48 -> 'p';
      case 0x49 -> 'q';
      case 0x4a -> 'r';
      case 0x4b -> 's';
      case 0x4c -> 't';
      case 0x4d -> 'u';
      case 0x4e -> 'v';
      case 0x4f -> 'w';
      case 0x50 -> 'x';
      case 0x51 -> 'y';
      case 0x52 -> 'z';
      case 0x53 -> '[';
      case 0x54 -> ']';
      case 0x55 -> ';';
      case 0x56 -> '□';
      case 0x57 -> 'á';
      case 0x58 -> 'é';
      case 0x59 -> 'í';
      case 0x5a -> 'ó';
      case 0x5b -> 'ú';
      case 0x5c -> 'ñ';
      case 0x5d -> 'ü';
      case 0x5e -> '¿';
      case 0x5f -> '¡';
      case 0x60 -> 'Á';
      case 0x61 -> 'É';
      case 0x62 -> 'Í';
      case 0x63 -> 'Ó';
      case 0x64 -> 'Ú';
      case 0x65 -> 'Ñ';
      case 0x66 -> 'Ü';
      case 0xa1ff -> '\n';
      default -> '?';
    };
  }

  @Override
  public String toString() {
    return this.get();
  }
}
