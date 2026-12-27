
# Project Development Rules

## Session Handoff Rule

- Always read `HANDOFF.md` in the project root before starting any task.
- After completing changes, update the relevant sections of `HANDOFF.md` (features, invariants, known bugs, regression checklist, changelog) so it stays accurate for the next session.

## Graphify-First Workflow

Before making code changes:

1. Use the existing Graphify knowledge graph to locate relevant files, components, functions, and dependencies.
2. Avoid reading the entire codebase when unnecessary.
3. Read only the relevant source files and code sections before editing.
4. For simple changes involving images, links, text, colors, contact details, and business information, locate and update the existing values directly.
5. Check for shared references and dependencies before modifying anything.
6. Avoid modifying unrelated files or components.
7. If the graph is missing or outdated, update it before relying on it.
8. If Graphify cannot answer a question, inspect the relevant source code directly.

## Before Editing

Briefly identify:
- Files that need modification.
- What needs to change.
- Potential side effects.

## After Editing

1. Run appropriate tests and build checks.
2. Verify that the requested changes work.
3. Report modified files and test results.
4. Do not make unrelated changes.

## Priority

Prioritize accuracy, minimal file exploration, efficient token usage, and minimal code changes.


## Investigation Scope Rules

When using Graphify:

1. Investigate only the specific question or task I requested.
2. Do not automatically investigate other interesting graph connections.
3. Do not suggest tracing additional relationships after completing the requested investigation.
4. Do not ask me whether I want to investigate another component.
5. Stop when the requested question has been answered with sufficient evidence.
6. Do not expand the scope unless I explicitly request it.
7. Keep explanations concise and focused.
8. Never modify code during an investigation unless I explicitly authorize it.

After completing the task, provide the findings and wait for my next instruction.

## Automatic Graphify Usage

- Consult Graphify automatically when a task involves understanding project architecture, dependencies, multiple files, or complex code changes.
- Use Graphify for simple changes only when it helps locate the relevant code faster.
- Do not rebuild the graph for every task.
- If the graph is outdated, update it before relying on it.
- Never investigate unrelated graph connections.
- Follow all existing project instructions.


