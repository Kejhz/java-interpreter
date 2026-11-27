# MiniLang: Java Compiler Front-End and Interpreter

A small programming language implemented in Java with no dependencies.

**Pipeline:** lexical analysis, recursive descent parsing into an AST, semantic analysis, tree-walking interpretation.

## Language
Numbers, strings, booleans, `let` variables, assignment, `if/else`, `while`, blocks with lexical scope,
functions with recursion and `return`, `and`/`or` short-circuiting, `print`, and `//` comments.

```
fun fib(n) {
  if (n < 2) return n;
  return fib(n - 1) + fib(n - 2);
}
print fib(15);
```

## Error handling
Each stage reports positioned, structured errors (`[syntax error at 2:5] Expected ';' ...`).
The lexer and parser collect several errors per run (the parser resynchronises at statement boundaries).
The semantic analyzer catches undeclared names, redeclaration in the same scope, wrong argument counts,
calling non-functions, and `return` outside a function. The interpreter reports type errors,
division by zero and stack overflow.

## Build and run
```bash
javac -d out src/minilang/*.java
java -cp out minilang.Main examples/fib.ml          # run a program
java -cp out minilang.Main --ast examples/fib.ml    # print the syntax tree
java -cp out minilang.TestRunner                    # run the tests
```

## Tests
38 test cases covering evaluation, scoping, functions, and lexical, syntax, semantic and runtime errors.
All 38 pass.
