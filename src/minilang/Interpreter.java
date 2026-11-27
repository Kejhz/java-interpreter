package minilang;

import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import minilang.Node.*;
import minilang.Token.Type;

/** Tree-walking interpreter over the AST. */
public class Interpreter {
    private static final int MAX_CALL_DEPTH = 1000;

    private static class Env {
        final Env parent;
        final Map<String, Object> vars = new HashMap<>();

        Env(Env parent) {
            this.parent = parent;
        }

        Env owner(String name) {
            for (Env e = this; e != null; e = e.parent) if (e.vars.containsKey(name)) return e;
            return null;
        }
    }

    private record Function(Fun decl, Env closure) { }

    private static class ReturnSignal extends RuntimeException {
        final Object value;

        ReturnSignal(Object value) {
            super(null, null, false, false);
            this.value = value;
        }
    }

    private final PrintStream out;
    private Env env = new Env(null);
    private int depth = 0;

    public Interpreter(PrintStream out) {
        this.out = out;
    }

    public void run(List<Stmt> program) {
        for (Stmt s : program) exec(s);
    }

    private void exec(Stmt s) {
        if (s instanceof Let l) {
            env.vars.put(l.name().lexeme(), l.init() == null ? null : eval(l.init()));
        } else if (s instanceof Print p) {
            out.println(show(eval(p.expr())));
        } else if (s instanceof ExprStmt e) {
            eval(e.expr());
        } else if (s instanceof Block b) {
            execBlock(b.body(), new Env(env));
        } else if (s instanceof If i) {
            if (truthy(eval(i.cond()))) exec(i.then());
            else if (i.otherwise() != null) exec(i.otherwise());
        } else if (s instanceof While w) {
            while (truthy(eval(w.cond()))) exec(w.body());
        } else if (s instanceof Fun f) {
            env.vars.put(f.name().lexeme(), new Function(f, env));
        } else if (s instanceof Return r) {
            throw new ReturnSignal(r.value() == null ? null : eval(r.value()));
        }
    }

    private void execBlock(List<Stmt> body, Env scope) {
        Env previous = env;
        try {
            env = scope;
            for (Stmt s : body) exec(s);
        } finally {
            env = previous;
        }
    }

    private Object eval(Expr e) {
        if (e instanceof Num n) return n.value();
        if (e instanceof Str s) return s.value();
        if (e instanceof Bool b) return b.value();
        if (e instanceof Var v) {
            Env owner = env.owner(v.name().lexeme());
            if (owner == null) throw rt(v.name(), "Undefined variable '" + v.name().lexeme() + "'");
            return owner.vars.get(v.name().lexeme());
        }
        if (e instanceof Assign a) {
            Env owner = env.owner(a.name().lexeme());
            if (owner == null) throw rt(a.name(), "Undefined variable '" + a.name().lexeme() + "'");
            Object value = eval(a.value());
            owner.vars.put(a.name().lexeme(), value);
            return value;
        }
        if (e instanceof Unary u) {
            Object r = eval(u.right());
            if (u.op().type() == Type.BANG) return !truthy(r);
            if (!(r instanceof Double d)) throw rt(u.op(), "Operand of '-' must be a number");
            return -d;
        }
        if (e instanceof Logical l) {
            Object left = eval(l.left());
            if (l.op().type() == Type.OR) return truthy(left) ? left : eval(l.right());
            return !truthy(left) ? left : eval(l.right());
        }
        if (e instanceof Binary b) return binary(b);
        if (e instanceof Call c) return call(c);
        throw new IllegalStateException("Unknown expression: " + e);
    }

    private Object binary(Binary b) {
        Object l = eval(b.left());
        Object r = eval(b.right());
        Token op = b.op();
        switch (op.type()) {
            case EQ_EQ: return equal(l, r);
            case BANG_EQ: return !equal(l, r);
            case PLUS:
                if (l instanceof Double x && r instanceof Double y) return x + y;
                if (l instanceof String || r instanceof String) return show(l) + show(r);
                throw rt(op, "Operands of '+' must be numbers or strings");
            default:
        }
        if (!(l instanceof Double x) || !(r instanceof Double y)) {
            throw rt(op, "Operands of '" + op.lexeme() + "' must be numbers");
        }
        return switch (op.type()) {
            case MINUS -> x - y;
            case STAR -> x * y;
            case SLASH -> {
                if (y == 0) throw rt(op, "Division by zero");
                yield x / y;
            }
            case PERCENT -> {
                if (y == 0) throw rt(op, "Modulo by zero");
                yield x % y;
            }
            case LT -> x < y;
            case LE -> x <= y;
            case GT -> x > y;
            case GE -> x >= y;
            default -> throw rt(op, "Unknown operator");
        };
    }

    private Object call(Call c) {
        Object callee = env.owner(c.callee().lexeme()) == null ? null
                : env.owner(c.callee().lexeme()).vars.get(c.callee().lexeme());
        if (!(callee instanceof Function f)) {
            throw rt(c.callee(), "'" + c.callee().lexeme() + "' is not a function");
        }
        if (f.decl().params().size() != c.args().size()) {
            throw rt(c.callee(), "Expected " + f.decl().params().size() + " argument(s) but got " + c.args().size());
        }
        if (depth >= MAX_CALL_DEPTH) throw rt(c.callee(), "Stack overflow (call depth > " + MAX_CALL_DEPTH + ")");
        Env scope = new Env(f.closure());
        for (int i = 0; i < c.args().size(); i++) {
            scope.vars.put(f.decl().params().get(i).lexeme(), eval(c.args().get(i)));
        }
        depth++;
        try {
            execBlock(f.decl().body(), scope);
        } catch (ReturnSignal r) {
            return r.value;
        } finally {
            depth--;
        }
        return null;
    }

    private static boolean truthy(Object o) {
        if (o == null) return false;
        if (o instanceof Boolean b) return b;
        return true;
    }

    private static boolean equal(Object a, Object b) {
        if (a == null) return b == null;
        return a.equals(b);
    }

    public static String show(Object o) {
        if (o == null) return "nil";
        if (o instanceof Double d) {
            if (d == Math.floor(d) && !Double.isInfinite(d)) return String.valueOf(d.longValue());
            return d.toString();
        }
        if (o instanceof Function f) return "<fun " + f.decl().name().lexeme() + ">";
        return o.toString();
    }

    private LangError rt(Token at, String msg) {
        return new LangError("runtime", at.line(), at.col(), msg);
    }
}
