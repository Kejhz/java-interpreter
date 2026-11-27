package minilang;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import minilang.Node.*;

/** Semantic analysis: scoping, redeclaration, arity and return-placement checks. */
public class SemanticAnalyzer {
    /** name -> arity for functions, -1 for plain variables */
    private final Deque<Map<String, Integer>> scopes = new ArrayDeque<>();
    private final List<LangError> errors = new ArrayList<>();
    private int functionDepth = 0;

    public void analyze(List<Stmt> program) {
        scopes.push(new HashMap<>());
        program.forEach(this::stmt);
        scopes.pop();
        if (!errors.isEmpty()) throw new LangError.Multiple(errors);
    }

    private void stmt(Stmt s) {
        if (s instanceof Let l) {
            if (l.init() != null) expr(l.init());
            declare(l.name(), -1);
        } else if (s instanceof Fun f) {
            declare(f.name(), f.params().size());
            scopes.push(new HashMap<>());
            for (Token p : f.params()) declare(p, -1);
            functionDepth++;
            f.body().forEach(this::stmt);
            functionDepth--;
            scopes.pop();
        } else if (s instanceof Block b) {
            scopes.push(new HashMap<>());
            b.body().forEach(this::stmt);
            scopes.pop();
        } else if (s instanceof If i) {
            expr(i.cond());
            stmt(i.then());
            if (i.otherwise() != null) stmt(i.otherwise());
        } else if (s instanceof While w) {
            expr(w.cond());
            stmt(w.body());
        } else if (s instanceof Print p) {
            expr(p.expr());
        } else if (s instanceof ExprStmt e) {
            expr(e.expr());
        } else if (s instanceof Return r) {
            if (functionDepth == 0) {
                err(r.keyword(), "Cannot return from top-level code");
            }
            if (r.value() != null) expr(r.value());
        }
    }

    private void expr(Expr e) {
        if (e instanceof Var v) {
            resolve(v.name());
        } else if (e instanceof Assign a) {
            Integer kind = resolve(a.name());
            if (kind != null && kind >= 0) err(a.name(), "Cannot assign to function '" + a.name().lexeme() + "'");
            expr(a.value());
        } else if (e instanceof Unary u) {
            expr(u.right());
        } else if (e instanceof Binary b) {
            expr(b.left());
            expr(b.right());
        } else if (e instanceof Logical l) {
            expr(l.left());
            expr(l.right());
        } else if (e instanceof Call c) {
            Integer arity = resolve(c.callee());
            if (arity != null) {
                if (arity < 0) {
                    err(c.callee(), "'" + c.callee().lexeme() + "' is not a function");
                } else if (arity != c.args().size()) {
                    err(c.callee(), "Function '" + c.callee().lexeme() + "' expects " + arity
                            + " argument(s) but got " + c.args().size());
                }
            }
            c.args().forEach(this::expr);
        }
    }

    private void declare(Token name, int arity) {
        Map<String, Integer> scope = scopes.peek();
        if (scope.containsKey(name.lexeme())) {
            err(name, "'" + name.lexeme() + "' is already declared in this scope");
        }
        scope.put(name.lexeme(), arity);
    }

    private Integer resolve(Token name) {
        for (Map<String, Integer> scope : scopes) {
            if (scope.containsKey(name.lexeme())) return scope.get(name.lexeme());
        }
        err(name, "Undeclared name '" + name.lexeme() + "'");
        return null;
    }

    private void err(Token at, String msg) {
        errors.add(new LangError("semantic", at.line(), at.col(), msg));
    }
}
