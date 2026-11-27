package minilang;

import java.util.ArrayList;
import java.util.List;

import minilang.Node.*;
import minilang.Token.Type;

/**
 * Recursive descent parser.
 *
 * <pre>
 * program     -> declaration* EOF
 * declaration -> funDecl | letDecl | statement
 * statement   -> printStmt | ifStmt | whileStmt | returnStmt | block | exprStmt
 * expression  -> assignment
 * assignment  -> IDENT "=" assignment | logicOr
 * logicOr     -> logicAnd ("or" logicAnd)*
 * logicAnd    -> equality ("and" equality)*
 * equality    -> comparison (("==" | "!=") comparison)*
 * comparison  -> term (("&lt;" | "&lt;=" | "&gt;" | "&gt;=") term)*
 * term        -> factor (("+" | "-") factor)*
 * factor      -> unary (("*" | "/" | "%") unary)*
 * unary       -> ("!" | "-") unary | call
 * call        -> primary ("(" arguments? ")")*
 * </pre>
 */
public class Parser {
    private static class ParseError extends RuntimeException { }

    private final List<Token> tokens;
    private final List<LangError> errors = new ArrayList<>();
    private int current = 0;

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    public List<Stmt> parse() {
        List<Stmt> program = new ArrayList<>();
        while (!check(Type.EOF)) {
            Stmt s = declaration();
            if (s != null) program.add(s);
        }
        if (!errors.isEmpty()) throw new LangError.Multiple(errors);
        return program;
    }

    // ---- statements ----

    private Stmt declaration() {
        try {
            if (match(Type.FUN)) return function();
            if (match(Type.LET)) return letDecl();
            return statement();
        } catch (ParseError e) {
            synchronize();
            return null;
        }
    }

    private Stmt function() {
        Token name = consume(Type.IDENT, "Expected function name");
        consume(Type.LPAREN, "Expected '(' after function name");
        List<Token> params = new ArrayList<>();
        if (!check(Type.RPAREN)) {
            do {
                params.add(consume(Type.IDENT, "Expected parameter name"));
            } while (match(Type.COMMA));
        }
        consume(Type.RPAREN, "Expected ')' after parameters");
        consume(Type.LBRACE, "Expected '{' before function body");
        return new Fun(name, params, blockBody());
    }

    private Stmt letDecl() {
        Token name = consume(Type.IDENT, "Expected variable name");
        Expr init = null;
        if (match(Type.EQ)) init = expression();
        consume(Type.SEMI, "Expected ';' after variable declaration");
        return new Let(name, init);
    }

    private Stmt statement() {
        if (match(Type.PRINT)) {
            Expr e = expression();
            consume(Type.SEMI, "Expected ';' after print value");
            return new Print(e);
        }
        if (match(Type.IF)) return ifStmt();
        if (match(Type.WHILE)) {
            consume(Type.LPAREN, "Expected '(' after 'while'");
            Expr cond = expression();
            consume(Type.RPAREN, "Expected ')' after condition");
            return new While(cond, statement());
        }
        if (match(Type.RETURN)) {
            Token kw = previous();
            Expr value = check(Type.SEMI) ? null : expression();
            consume(Type.SEMI, "Expected ';' after return value");
            return new Return(kw, value);
        }
        if (match(Type.LBRACE)) return new Block(blockBody());
        Expr e = expression();
        consume(Type.SEMI, "Expected ';' after expression");
        return new ExprStmt(e);
    }

    private Stmt ifStmt() {
        consume(Type.LPAREN, "Expected '(' after 'if'");
        Expr cond = expression();
        consume(Type.RPAREN, "Expected ')' after condition");
        Stmt then = statement();
        Stmt otherwise = match(Type.ELSE) ? statement() : null;
        return new If(cond, then, otherwise);
    }

    private List<Stmt> blockBody() {
        List<Stmt> body = new ArrayList<>();
        while (!check(Type.RBRACE) && !check(Type.EOF)) {
            Stmt s = declaration();
            if (s != null) body.add(s);
        }
        consume(Type.RBRACE, "Expected '}' to close block");
        return body;
    }

    // ---- expressions ----

    private Expr expression() {
        return assignment();
    }

    private Expr assignment() {
        Expr left = logicOr();
        if (match(Type.EQ)) {
            Token eq = previous();
            Expr value = assignment();
            if (left instanceof Var v) return new Assign(v.name(), value);
            report(eq, "Invalid assignment target");
        }
        return left;
    }

    private Expr logicOr() {
        Expr e = logicAnd();
        while (match(Type.OR)) e = new Logical(e, previous(), logicAnd());
        return e;
    }

    private Expr logicAnd() {
        Expr e = equality();
        while (match(Type.AND)) e = new Logical(e, previous(), equality());
        return e;
    }

    private Expr equality() {
        Expr e = comparison();
        while (match(Type.EQ_EQ, Type.BANG_EQ)) e = new Binary(e, previous(), comparison());
        return e;
    }

    private Expr comparison() {
        Expr e = term();
        while (match(Type.LT, Type.LE, Type.GT, Type.GE)) e = new Binary(e, previous(), term());
        return e;
    }

    private Expr term() {
        Expr e = factor();
        while (match(Type.PLUS, Type.MINUS)) e = new Binary(e, previous(), factor());
        return e;
    }

    private Expr factor() {
        Expr e = unary();
        while (match(Type.STAR, Type.SLASH, Type.PERCENT)) e = new Binary(e, previous(), unary());
        return e;
    }

    private Expr unary() {
        if (match(Type.BANG, Type.MINUS)) return new Unary(previous(), unary());
        return call();
    }

    private Expr call() {
        Expr e = primary();
        while (match(Type.LPAREN)) {
            if (!(e instanceof Var v)) {
                throw error(previous(), "Only named functions can be called");
            }
            List<Expr> args = new ArrayList<>();
            if (!check(Type.RPAREN)) {
                do {
                    args.add(expression());
                } while (match(Type.COMMA));
            }
            consume(Type.RPAREN, "Expected ')' after arguments");
            e = new Call(v.name(), args);
        }
        return e;
    }

    private Expr primary() {
        if (match(Type.NUMBER)) return new Num((Double) previous().literal());
        if (match(Type.STRING)) return new Str((String) previous().literal());
        if (match(Type.TRUE)) return new Bool(true);
        if (match(Type.FALSE)) return new Bool(false);
        if (match(Type.IDENT)) return new Var(previous());
        if (match(Type.LPAREN)) {
            Expr e = expression();
            consume(Type.RPAREN, "Expected ')' after expression");
            return e;
        }
        throw error(peek(), "Expected expression");
    }

    // ---- helpers ----

    private boolean match(Type... types) {
        for (Type t : types) {
            if (check(t)) {
                current++;
                return true;
            }
        }
        return false;
    }

    private boolean check(Type t) {
        return peek().type() == t;
    }

    private Token peek() {
        return tokens.get(current);
    }

    private Token previous() {
        return tokens.get(current - 1);
    }

    private Token consume(Type t, String msg) {
        if (check(t)) return tokens.get(current++);
        throw error(peek(), msg);
    }

    private ParseError error(Token at, String msg) {
        report(at, msg);
        return new ParseError();
    }

    private void report(Token at, String msg) {
        String where = at.type() == Type.EOF ? "at end of input" : "at '" + at.lexeme() + "'";
        errors.add(new LangError("syntax", at.line(), at.col(), msg + " (" + where + ")"));
    }

    /** Skip ahead to a likely statement boundary so later errors can still be found. */
    private void synchronize() {
        while (!check(Type.EOF)) {
            if (tokens.get(current).type() == Type.SEMI) {
                current++;
                return;
            }
            switch (peek().type()) {
                case LET, FUN, IF, WHILE, PRINT, RETURN -> { return; }
                default -> current++;
            }
        }
    }
}
