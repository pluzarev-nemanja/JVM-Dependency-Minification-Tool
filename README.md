# JVM Dependency Minification Tool

This project implements a **bytecode-level dependency analyzer** for Kotlin (and Java) classes.  
It uses the [ASM library](https://asm.ow2.io/) to traverse compiled `.class` files and recursively collect all class dependencies that are *reachable* from a given starting set — for example, classes declared in a file or listed in a configuration file (`rules.txt`).

---

## ✨ Features

- Recursively traverses dependencies between classes using bytecode analysis.
- Detects:
  - Superclasses and interfaces  
  - Field types  
  - Method parameter and return types  
  - Classes referenced inside method bytecode (`NEW`, `INVOKE*`, field accesses, etc.)
- Works across the entire JAR or within a specific file.
- Outputs a set of all **reachable** (i.e., dependency) classes.
- Ready for integration with tools like **JAR minimizers**, **obfuscators**, or **static analyzers**.
