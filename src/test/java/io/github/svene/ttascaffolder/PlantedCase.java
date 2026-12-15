package io.github.svene.ttascaffolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * Plants one violation, a folder {@code verify-fails/<state>/<case>/}, in a clean project of its state: copies the
 * case's new files to their paths and applies its {@code edits} file (format: CONTRIBUTING.md, "Planted cases").
 * Anything that does not fit the clean project is an error naming the case and the file, never skipped.
 * <p>
 * {@code bin/matrix} runs this file directly ({@code java PlantedCase.java <case dir> <project dir>}), so it uses
 * only the JDK. Every file it plants gets a fresh modification time: else Maven takes a replaced {@code .java} as
 * older than its {@code .class} and skips it.
 */
final class PlantedCase {

    /** Replaces the lines {@code before}, which the file must hold exactly once, with {@code after}. */
    record Edit(int line, String file, List<String> before, List<String> after) {
    }

    static final class PlantException extends RuntimeException {
        PlantException(String message) {
            super(message);
        }
    }

    private PlantedCase() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: java PlantedCase.java <case dir> <project dir>");
            System.exit(2);
        }
        try {
            plant(Path.of(args[0]), Path.of(args[1]));
        } catch (PlantException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    static void plant(Path caseDir, Path project) throws IOException {
        Path dir = caseDir.toAbsolutePath().normalize();
        String name = dir.getParent().getFileName() + "/" + dir.getFileName();
        Path editsFile = dir.resolve("edits");
        List<Edit> edits = Files.exists(editsFile) ? parse(name, Files.readAllLines(editsFile)) : List.of();
        for (Edit edit : edits) apply(name, edit, project);

        List<Path> files;
        try (Stream<Path> s = Files.walk(dir)) {
            files = s.filter(Files::isRegularFile).map(dir::relativize).sorted().toList();
        }
        for (Path file : files) {
            if (file.equals(Path.of("edits")) || file.equals(Path.of("expect"))) continue;
            Path target = project.resolve(file);
            if (Files.exists(target)) {
                throw new PlantException(name + ": " + file + " exists in the clean project; change it in the edits file, not with a copy");
            }
            Files.createDirectories(target.getParent());
            Files.copy(dir.resolve(file), target);
        }
    }

    static List<Edit> parse(String name, List<String> lines) {
        List<Edit> edits = new ArrayList<>();
        Edit current = null;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String at = name + ": edits line " + (i + 1) + ": ";
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("@@ ")) {
                current = new Edit(i + 1, line.substring(3).strip(), new ArrayList<>(), new ArrayList<>());
                edits.add(current);
                continue;
            }
            if (current == null) throw new PlantException(at + "expected \"@@ <file>\", not: " + line);
            String text = line.substring(1);
            switch (line.charAt(0)) {
                case '-' -> current.before().add(text);
                case '+' -> current.after().add(text);
                case ' ' -> {
                    current.before().add(text);
                    current.after().add(text);
                }
                default -> throw new PlantException(at + "must start with '-', '+', a space, '@@ ' or '#': " + line);
            }
        }
        if (edits.isEmpty()) throw new PlantException(name + ": the edits file has no edit");
        for (Edit edit : edits) {
            String at = name + ": edits line " + edit.line() + ": the edit of " + edit.file();
            if (edit.before().isEmpty()) throw new PlantException(at + " has no '-' or context line to find its place by");
            if (edit.before().equals(edit.after())) throw new PlantException(at + " changes nothing");
        }
        return edits;
    }

    private static void apply(String name, Edit edit, Path project) throws IOException {
        Path file = project.resolve(edit.file());
        String at = name + ": edits line " + edit.line() + ": ";
        if (!Files.isRegularFile(file)) throw new PlantException(at + edit.file() + " is not in the clean project");
        // split, not readAllLines: the last element keeps whether the file ends with a newline
        List<String> lines = new ArrayList<>(List.of(Files.readString(file).split("\n", -1)));
        int first = Collections.indexOfSubList(lines, edit.before());
        if (first < 0) {
            throw new PlantException(at + "text not found in " + edit.file() + ":\n" + String.join("\n", edit.before()));
        }
        if (Collections.indexOfSubList(lines.subList(first + 1, lines.size()), edit.before()) >= 0) {
            throw new PlantException(at + "text found more than once in " + edit.file() + ", add context lines:\n"
                    + String.join("\n", edit.before()));
        }
        List<String> found = lines.subList(first, first + edit.before().size());
        found.clear();
        found.addAll(edit.after());
        Files.writeString(file, String.join("\n", lines));
    }
}
