package librarian;

import java.io.File;

/** What Librarian decided to do with one recording. */
final class Plan {
  enum Kind { TV, MOVIE }

  final Kind kind;
  /** One entry per SageTV segment; sources[i] is relocated to destinations[i]. */
  final File[] sources;
  final File[] destinations;
  final boolean archive;

  Plan(Kind kind, File[] sources, File[] destinations, boolean archive) {
    this.kind = kind;
    this.sources = sources;
    this.destinations = destinations;
    this.archive = archive;
  }

  File source() { return sources[0]; }
  File destination() { return destinations[0]; }
  boolean multiSegment() { return sources.length > 1; }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder(kind.toString());
    for (int i = 0; i < sources.length; i++) {
      sb.append(i == 0 ? " " : "; ").append(sources[i]).append(" -> ").append(destinations[i]);
    }
    return sb.append(archive ? " (archive)" : "").toString();
  }
}

/** Why a recording was not relocated. */
final class Skip extends Exception {
  Skip(String reason) {
    super(reason);
  }
}
