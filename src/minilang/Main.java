package minilang;

import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import minilang.Node.Stmt;

public class Main {
    /** Runs a full program through lexer, parser, analyzer and interpreter. */
    public static void run(String source, PrintStream out) {
        List<Token> tokens = new Lexer(source).scan();
        List<Stmt> program = new Parser(tokens).parse();
        new SemanticAnalyzer().analyze(program);
        new Interpreter(out).run(program);
    }

    public static String dumpAst(String source) {
        List<Stmt> program = new Parser(new Lexer(source).scan()).parse();
        StringBuilder sb = new StringBuilder();
        program.forEach(s -> sb.append(Node.dump(s)));
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: java minilang.Main [--ast] <file.ml>");
            System.exit(64);
        }
        boolean ast = args[0].equals("--ast");
        String source = Files.readString(Path.of(args[args.length - 1]));
        try {
            if (ast) System.out.print(dumpAst(source));
            else run(source, System.out);
        } catch (LangError.Multiple e) {
            System.err.println(e.getMessage());
            System.exit(65);
        } catch (LangError e) {
            System.err.println(e);
            System.exit(70);
        }
    }
}
