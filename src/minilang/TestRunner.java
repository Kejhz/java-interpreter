package minilang;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/** Dependency-free test runner: each case is source plus expected output or expected error text. */
public class TestRunner {
    record Case(String name, String src, String expectOut, String expectErr) { }

    static Case ok(String name, String src, String out) {
        return new Case(name, src, out, null);
    }

    static Case fail(String name, String src, String errContains) {
        return new Case(name, src, null, errContains);
    }

    public static void main(String[] args) {
        List<Case> cases = new ArrayList<>();
        // parsing + evaluation
        cases.add(ok("arithmetic precedence", "print 1 + 2 * 3;", "7\n"));
        cases.add(ok("parentheses", "print (1 + 2) * 3;", "9\n"));
        cases.add(ok("unary minus", "print -4 + 10;", "6\n"));
        cases.add(ok("float math", "print 7 / 2;", "3.5\n"));
        cases.add(ok("modulo", "print 17 % 5;", "2\n"));
        cases.add(ok("string concat", "print \"a\" + \"b\";", "ab\n"));
        cases.add(ok("string + number", "print \"n=\" + 3;", "n=3\n"));
        cases.add(ok("comparison", "print 3 <= 3; print 4 < 3;", "true\nfalse\n"));
        cases.add(ok("equality", "print 1 == 1; print \"a\" != \"b\";", "true\ntrue\n"));
        cases.add(ok("logical short circuit", "print false and (1/0); print true or (1/0);", "false\ntrue\n"));
        cases.add(ok("variables and assignment", "let x = 2; x = x * 5; print x;", "10\n"));
        cases.add(ok("chained assignment", "let a = 0; let b = 0; a = b = 4; print a + b;", "8\n"));
        cases.add(ok("block scope shadowing", "let x = 1; { let x = 2; print x; } print x;", "2\n1\n"));
        cases.add(ok("if else", "if (1 > 2) print \"a\"; else print \"b\";", "b\n"));
        cases.add(ok("while loop", "let i = 0; let s = 0; while (i < 5) { s = s + i; i = i + 1; } print s;", "10\n"));
        cases.add(ok("function call", "fun add(a, b) { return a + b; } print add(2, 3);", "5\n"));
        cases.add(ok("recursion", "fun fact(n) { if (n <= 1) return 1; return n * fact(n - 1); } print fact(10);", "3628800\n"));
        cases.add(ok("fibonacci", "fun fib(n) { if (n < 2) return n; return fib(n-1) + fib(n-2); } print fib(15);", "610\n"));
        cases.add(ok("nested function declaration", "fun make() { let c = 0; fun inc() { c = c + 1; return c; } return inc; } print 1;", "1\n"));
        cases.add(ok("comments ignored", "// hello\nprint 1; // trailing\n", "1\n"));
        cases.add(ok("uninitialised is nil", "let x; print x;", "nil\n"));
        cases.add(ok("string escapes", "print \"a\\tb\";", "a\tb\n"));
        // lexical errors
        cases.add(fail("unexpected character", "let x = 3 @ 4;", "Unexpected character '@'"));
        cases.add(fail("unterminated string", "print \"abc;", "Unterminated string"));
        // syntax errors
        cases.add(fail("missing semicolon", "print 1", "Expected ';'"));
        cases.add(fail("missing paren", "print (1 + 2;", "Expected ')'"));
        cases.add(fail("bad assignment target", "let a = 1; 3 = a;", "Invalid assignment target"));
        cases.add(fail("missing expression", "let x = ;", "Expected expression"));
        cases.add(fail("unclosed block", "{ print 1;", "Expected '}'"));
        // semantic errors
        cases.add(fail("undeclared variable", "print y;", "Undeclared name 'y'"));
        cases.add(fail("redeclaration", "let a = 1; let a = 2;", "already declared"));
        cases.add(fail("wrong arity", "fun f(a) { return a; } print f(1, 2);", "expects 1 argument"));
        cases.add(fail("return at top level", "return 1;", "Cannot return from top-level"));
        cases.add(fail("call non-function", "let x = 1; x();", "not a function"));
        // runtime errors
        cases.add(fail("division by zero", "print 1 / 0;", "Division by zero"));
        cases.add(fail("type error", "print \"a\" - 1;", "must be numbers"));
        cases.add(fail("stack overflow", "fun f() { return f(); } f();", "Stack overflow"));

        // multiple errors are reported together
        cases.add(fail("multiple syntax errors", "print 1\nlet = 3;\nprint (2;", "syntax error at 2"));

        int passed = 0;
        for (Case c : cases) {
            String result = runCase(c);
            if (result == null) {
                passed++;
                System.out.println("PASS  " + c.name());
            } else {
                System.out.println("FAIL  " + c.name() + " -> " + result);
            }
        }
        System.out.println("\n" + passed + "/" + cases.size() + " tests passed");
        if (passed != cases.size()) System.exit(1);
    }

    /** Returns null on success, or a description of the failure. */
    static String runCase(Case c) {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            Main.run(c.src(), new PrintStream(buf));
            if (c.expectErr() != null) return "expected error containing '" + c.expectErr() + "' but ran fine";
            String got = buf.toString();
            return got.equals(c.expectOut()) ? null : "expected " + esc(c.expectOut()) + " got " + esc(got);
        } catch (LangError | LangError.Multiple e) {
            if (c.expectErr() == null) return "unexpected error: " + e.getMessage();
            return e.toString().contains(c.expectErr()) || e.getMessage().contains(c.expectErr())
                    ? null : "error '" + e.getMessage() + "' missing '" + c.expectErr() + "'";
        }
    }

    private static String esc(String s) {
        return "\"" + s.replace("\n", "\\n").replace("\t", "\\t") + "\"";
    }
}
