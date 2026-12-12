# Third-party notices

The mod itself is MIT licensed (see `LICENSE`). It bundles one third-party library.

## JLayer 1.0.1

- Used for decoding MP3 files in the head unit.
- Project: JavaZoom JLayer, <http://www.javazoom.net/javalayer/javalayer.html>
- Maven coordinates: `javazoom:jlayer:1.0.1`
- Source code: <https://repo1.maven.org/maven2/javazoom/jlayer/1.0.1/jlayer-1.0.1-sources.jar>
- Licence: GNU Lesser General Public License. The source headers grant it under the GNU Library General Public
  License, version 2 or (at your option) any later version; the mod uses it under version 2.1. The text of
  version 2.1 is in [`licenses/LGPL-2.1.txt`](licenses/LGPL-2.1.txt).

JLayer is not modified and is not compiled into the mod's own classes. It ships as a separate jar nested inside the
mod jar (Fabric jar-in-jar, under `META-INF/jars/`), so it can be replaced by a different build of the library:
unpack the mod jar, swap that nested jar and repack it, or remove the mod's copy and put a compatible
`jlayer` jar on the class path.
