package minilang;

public record Token(Type type, String lexeme, Object literal, int line, int col) {
    public enum Type {
        // literals
        NUMBER, STRING, IDENT,
        // keywords
        LET, FUN, RETURN, IF, ELSE, WHILE, PRINT, TRUE, FALSE, AND, OR,
        // operators
        PLUS, MINUS, STAR, SLASH, PERCENT, BANG, BANG_EQ, EQ, EQ_EQ, LT, LE, GT, GE,
        // punctuation
        LPAREN, RPAREN, LBRACE, RBRACE, COMMA, SEMI,
        EOF
    }

    @Override
    public String toString() {
        return type + " '" + lexeme + "' @" + line + ":" + col;
    }
}
