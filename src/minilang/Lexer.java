package minilang;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import minilang.Token.Type;

/** Lexical analysis: turns source text into a list of tokens. */
public class Lexer {
    private static final Map<String, Type> KEYWORDS = Map.ofEntries(
            Map.entry("let", Type.LET), Map.entry("fun", Type.FUN),
            Map.entry("return", Type.RETURN), Map.entry("if", Type.IF),
            Map.entry("else", Type.ELSE), Map.entry("while", Type.WHILE),
            Map.entry("print", Type.PRINT), Map.entry("true", Type.TRUE),
            Map.entry("false", Type.FALSE), Map.entry("and", Type.AND),
            Map.entry("or", Type.OR));

    private final String src;
    private final List<Token> tokens = new ArrayList<>();
    private final List<LangError> errors = new ArrayList<>();
    private int start = 0, pos = 0, line = 1, col = 1, startCol = 1;

    public Lexer(String src) {
        this.src = src;
    }

    public List<Token> scan() {
        while (!atEnd()) {
            start = pos;
            startCol = col;
            scanToken();
        }
        tokens.add(new Token(Type.EOF, "", null, line, col));
        if (!errors.isEmpty()) throw new LangError.Multiple(errors);
        return tokens;
    }

    private void scanToken() {
        char c = advance();
        switch (c) {
            case '(' -> add(Type.LPAREN);
            case ')' -> add(Type.RPAREN);
            case '{' -> add(Type.LBRACE);
            case '}' -> add(Type.RBRACE);
            case ',' -> add(Type.COMMA);
            case ';' -> add(Type.SEMI);
            case '+' -> add(Type.PLUS);
            case '-' -> add(Type.MINUS);
            case '*' -> add(Type.STAR);
            case '%' -> add(Type.PERCENT);
            case '!' -> add(match('=') ? Type.BANG_EQ : Type.BANG);
            case '=' -> add(match('=') ? Type.EQ_EQ : Type.EQ);
            case '<' -> add(match('=') ? Type.LE : Type.LT);
            case '>' -> add(match('=') ? Type.GE : Type.GT);
            case '/' -> {
                if (match('/')) {
                    while (!atEnd() && peek() != '\n') advance();
                } else {
                    add(Type.SLASH);
                }
            }
            case ' ', '\r', '\t', '\n' -> { }
            case '"' -> string();
            default -> {
                if (isDigit(c)) number();
                else if (isAlpha(c)) identifier();
                else error("Unexpected character '" + c + "'");
            }
        }
    }

    private void string() {
        StringBuilder sb = new StringBuilder();
        while (!atEnd() && peek() != '"') {
            char c = advance();
            if (c == '\\' && !atEnd()) {
                char n = advance();
                switch (n) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> error("Invalid escape sequence '\\" + n + "'");
                }
            } else {
                sb.append(c);
            }
        }
        if (atEnd()) {
            error("Unterminated string");
            return;
        }
        advance(); // closing quote
        tokens.add(new Token(Type.STRING, src.substring(start, pos), sb.toString(), line, startCol));
    }

    private void number() {
        while (isDigit(peek())) advance();
        if (peek() == '.' && isDigit(peekNext())) {
            advance();
            while (isDigit(peek())) advance();
        }
        String text = src.substring(start, pos);
        tokens.add(new Token(Type.NUMBER, text, Double.parseDouble(text), line, startCol));
    }

    private void identifier() {
        while (isAlpha(peek()) || isDigit(peek())) advance();
        String text = src.substring(start, pos);
        add(KEYWORDS.getOrDefault(text, Type.IDENT));
    }

    private void add(Type type) {
        tokens.add(new Token(type, src.substring(start, pos), null, line, startCol));
    }

    private void error(String msg) {
        errors.add(new LangError("lexical", line, startCol, msg));
    }

    private boolean match(char expected) {
        if (atEnd() || src.charAt(pos) != expected) return false;
        advance();
        return true;
    }

    private char advance() {
        char c = src.charAt(pos++);
        if (c == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return c;
    }

    private char peek() {
        return atEnd() ? '\0' : src.charAt(pos);
    }

    private char peekNext() {
        return pos + 1 >= src.length() ? '\0' : src.charAt(pos + 1);
    }

    private boolean atEnd() {
        return pos >= src.length();
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isAlpha(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_';
    }
}
