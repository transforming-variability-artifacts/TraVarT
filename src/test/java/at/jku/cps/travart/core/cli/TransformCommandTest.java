package at.jku.cps.travart.core.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import at.jku.cps.travart.core.helpers.TraVarTPluginManager;
import picocli.CommandLine;

/**
 * Runs the transform command, and the command of a single plugin, on files. The
 * plugin is {@link ListPlugin}.
 */
class TransformCommandTest {

	private static final String LIST = "A\nB\n";

	private static final String UVL = """
			features
			    Root
			        optional
			            A
			            B
			""";

	@TempDir
	private Path folder;

	private Path source;

	private Path target;

	@BeforeAll
	static void findPlugin() {
		TraVarTPluginManager.startPlugins();
	}

	@BeforeEach
	void createFolders() throws IOException {
		source = Files.createDirectory(folder.resolve("source"));
		target = Files.createDirectory(folder.resolve("target"));
	}

	private Path write(String name, String content) throws IOException {
		return Files.writeString(source.resolve(name), content);
	}

	private int transform(Path from, String sourceType, String targetType, String... options) {
		String[] arguments = Stream.concat(
				Stream.of(from.toString(), target.toString(), "--source-type", sourceType, "--target-type", targetType),
				Stream.of(options)).toArray(String[]::new);
		return new CommandLine(new TransformCommand()).execute(arguments);
	}

	private int transformWithPluginCommand(Path from, Path to, String... options) {
		String[] arguments = Stream.concat(Stream.of(from.toString(), to.toString()), Stream.of(options))
				.toArray(String[]::new);
		ListPlugin plugin = new ListPlugin();
		return CliUtils.cliPluginDelegate(arguments, plugin.getTransformer(), plugin.getSerializer(),
				plugin.getDeserializer());
	}

	private static List<String> filesIn(Path folder) throws IOException {
		try (Stream<Path> files = Files.list(folder)) {
			return files.map(f -> f.getFileName().toString()).sorted().toList();
		}
	}

	/** Reads a file and leaves out the differences in white space. */
	private static List<String> words(Path file) throws IOException {
		return Files.readString(file).lines().map(String::strip).filter(l -> !l.isEmpty()).toList();
	}

	@Test
	void pluginToUvl() throws IOException {
		assertEquals(0, transform(write("m.list", LIST), "List", "UVL"));
		assertEquals(List.of("features", "Root", "optional", "A", "B"), words(target.resolve("m.list.uvl")));
	}

	@Test
	void uvlToPlugin() throws IOException {
		assertEquals(0, transform(write("m.uvl", UVL), "UVL", "List"));
		assertEquals(LIST, Files.readString(target.resolve("m.uvl.list")));
	}

	@Test
	void inPlaceRoundtripEndsInSourceLanguage() throws IOException {
		assertEquals(0, transform(write("m.list", LIST), "List", "UVL", "--strategy", "ROUNDTRIP",
				"--inplace-roundtrip", "--strict"));
		assertEquals(LIST, Files.readString(target.resolve("m.list.list")));
		assertEquals(0,
				transform(write("m.uvl", UVL), "UVL", "List", "--strategy", "ROUNDTRIP", "--inplace-roundtrip", "--strict"));
		assertEquals(List.of("features", "Root", "optional", "A", "B"), words(target.resolve("m.uvl.uvl")));
	}

	@Test
	void noSerializeWritesNothing() throws IOException {
		assertEquals(0, transform(write("m.list", LIST), "List", "UVL", "--no-serialize", "--strict"));
		assertEquals(List.of(), filesIn(target));
	}

	@Test
	void brokenFileDoesNotStopTheFolder() throws IOException {
		write("broken.list", "?");
		write("m.list", LIST);
		assertEquals(0, transform(source, "List", "UVL"));
		assertEquals(List.of("m.list.uvl"), filesIn(target));
	}

	@Test
	void pluginCommandWritesToTargetFile() throws IOException {
		Path file = write("m.list", LIST);
		Path result = target.resolve("result.uvl");
		assertEquals(0, transformWithPluginCommand(file, result));
		assertEquals(LIST, Files.readString(file), "The source file must not change");
		assertTrue(Files.readString(result).contains("optional"));
	}

	@Test
	void pluginCommandReadsUvl() throws IOException {
		assertEquals(0, transformWithPluginCommand(write("m.uvl", UVL), target, "--from-uvl"));
		assertEquals(LIST, Files.readString(target.resolve("m.uvl.list")));
	}

	@Test
	void pluginCommandTransformsFolder() throws IOException {
		write("a.list", LIST);
		write("b.list", "C\n");
		assertEquals(0, transformWithPluginCommand(source, target.resolve("new")));
		assertEquals(List.of("a.list.uvl", "b.list.uvl"), filesIn(target.resolve("new")));
		assertEquals(LIST, Files.readString(source.resolve("a.list")), "The source file must not change");
	}
}
