# Local validation performed while preparing this ZIP

- Compiled the Task 1/2 Java classes with `javac` successfully (runtime available here: OpenJDK 21).
- Ran the 50-run, 8-thread synchronized experiment: **0 wrong, 0 hangs; 4,500 of 4,500 rows**.
- Confirmed the generated 50-row-per-file baseline: **4,500 valid rows; revenue 47043.42**.
- Also ran the unsafe experiment: it produced incorrect totals under concurrent execution.
- Maven/JUnit was not run in this preparation environment. Please run `mvn -q test` using your configured JDK 25 to verify the complete project and JUnit test.
