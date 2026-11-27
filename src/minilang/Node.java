package minilang;

import java.util.List;

/** Abstract syntax tree node definitions. */
public interface Node {
    interface Expr extends Node { }

    interface Stmt extends Node { }

    record Num(double value) implements Expr { }
    record Str(String value) implements Expr { }
    record Bool(boolean value) implements Expr { }
    record Var(Token name) implements Expr { }
    record Unary(Token op, Expr right) implements Expr { }
    record Binary(Expr left, Token op, Expr right) implements Expr { }
    record Logical(Expr left, Token op, Expr right) implements Expr { }
    record Assign(Token name, Expr value) implements Expr { }
    record Call(Token callee, List<Expr> args) implements Expr { }

    record Let(Token name, Expr init) implements Stmt { }
    record ExprStmt(Expr expr) implements Stmt { }
    record Print(Expr expr) implements Stmt { }
    record Block(List<Stmt> body) implements Stmt { }
    record If(Expr cond, Stmt then, Stmt otherwise) implements Stmt { }
    record While(Expr cond, Stmt body) implements Stmt { }
    record Fun(Token name, List<Token> params, List<Stmt> body) implements Stmt { }
    record Return(Token keyword, Expr value) implements Stmt { }

    /** Renders the tree as an indented, readable outline. */
    static String dump(Node n) {
        StringBuilder sb = new StringBuilder();
        dump(n, 0, sb);
        return sb.toString();
    }

    private static void line(StringBuilder sb, int d, String s) {
        sb.append("  ".repeat(d)).append(s).append('\n');
    }

    private static void dump(Node n, int d, StringBuilder sb) {
        if (n == null) {
            line(sb, d, "(none)");
        } else if (n instanceof Num x) {
            line(sb, d, "Num " + x.value());
        } else if (n instanceof Str x) {
            line(sb, d, "Str \"" + x.value() + "\"");
        } else if (n instanceof Bool x) {
            line(sb, d, "Bool " + x.value());
        } else if (n instanceof Var x) {
            line(sb, d, "Var " + x.name().lexeme());
        } else if (n instanceof Unary x) {
            line(sb, d, "Unary " + x.op().lexeme());
            dump(x.right(), d + 1, sb);
        } else if (n instanceof Binary x) {
            line(sb, d, "Binary " + x.op().lexeme());
            dump(x.left(), d + 1, sb);
            dump(x.right(), d + 1, sb);
        } else if (n instanceof Logical x) {
            line(sb, d, "Logical " + x.op().lexeme());
            dump(x.left(), d + 1, sb);
            dump(x.right(), d + 1, sb);
        } else if (n instanceof Assign x) {
            line(sb, d, "Assign " + x.name().lexeme());
            dump(x.value(), d + 1, sb);
        } else if (n instanceof Call x) {
            line(sb, d, "Call " + x.callee().lexeme());
            x.args().forEach(a -> dump(a, d + 1, sb));
        } else if (n instanceof Let x) {
            line(sb, d, "Let " + x.name().lexeme());
            dump(x.init(), d + 1, sb);
        } else if (n instanceof ExprStmt x) {
            line(sb, d, "ExprStmt");
            dump(x.expr(), d + 1, sb);
        } else if (n instanceof Print x) {
            line(sb, d, "Print");
            dump(x.expr(), d + 1, sb);
        } else if (n instanceof Block x) {
            line(sb, d, "Block");
            x.body().forEach(s -> dump(s, d + 1, sb));
        } else if (n instanceof If x) {
            line(sb, d, "If");
            dump(x.cond(), d + 1, sb);
            dump(x.then(), d + 1, sb);
            if (x.otherwise() != null) dump(x.otherwise(), d + 1, sb);
        } else if (n instanceof While x) {
            line(sb, d, "While");
            dump(x.cond(), d + 1, sb);
            dump(x.body(), d + 1, sb);
        } else if (n instanceof Fun x) {
            line(sb, d, "Fun " + x.name().lexeme() + "(" + x.params().stream()
                    .map(Token::lexeme).reduce((a, b) -> a + ", " + b).orElse("") + ")");
            x.body().forEach(s -> dump(s, d + 1, sb));
        } else if (n instanceof Return x) {
            line(sb, d, "Return");
            dump(x.value(), d + 1, sb);
        }
    }
}
