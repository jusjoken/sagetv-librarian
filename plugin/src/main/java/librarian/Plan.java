package librarian;

import java.io.File;

/** What Librarian decided to do with one recording. */
final class Plan {
  enum Kind { TV, MOVIE }

  final Kind kind;
  final File source;
  final File destination;
  final boolean archive;

  Plan(Kind kind, File source, File destination, boolean archive) {
    this.kind = kind;
    this.source = source;
    this.destination = destination;
    this.archive = archive;
  }

  @Override
  public String toString() {
    return kind + " " + source + " -> " + destination + (archive ? " (archive)" : "");
  }
}

/** Why a recording was not relocated. */
final class Skip extends Exception {
  Skip(String reason) {
    super(reason);
  }
}
