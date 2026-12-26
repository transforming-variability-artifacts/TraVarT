package at.jku.cps.travart.core.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Callable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.ISerializer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.exception.TransformationException;
import at.jku.cps.travart.core.io.TraVarTFileUtils;
import at.jku.cps.travart.core.io.UVLDeserializer;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

// TODO Implement features from main Transform command also in BootstrappedTransformCommand
@Command(name = "transform", version = "0.0.1", 
	description = "Transforms the given variability artifacts into another type. "
		+ "When run over a plugin, target type is limited to the transformer provided by the plugin; "
		+ "i.e., from/to UVL from/to the format supported by the plugin.")
public class BootstrappedTransformCommand implements Callable<Integer> {
	private static final Logger LOGGER = LogManager.getLogger(BootstrappedTransformCommand.class);

	private static String toStringList(final Iterable<String> fileExtensions) {
		StringBuilder builder = new StringBuilder();
		builder.append("{ ");
		for (String extension : fileExtensions) {
			builder.append(extension).append(",");
		}
		builder.deleteCharAt(builder.lastIndexOf(","));
		builder.append(" }");
		return builder.toString();
	}

	@Parameters(index = "0", description = "The source path to the variability artifact to transform. If the path is a folder, each variability artifact of the source type is transformed.")
	private Path sourcePath;

	@Parameters(index = "1", description = "The output path to which the variability artifact is transformed. For an existing folder, the name of the source file is used. If the source is given as a folder, this parameter must be a folder too.")
	private Path targetPath;
	
	@Option(names = {
			"--from-uvl"}, description = "If given, UVL will be set as the source type, i.e., the model will be transformed from UVL into the plugin's target type.")
	private boolean fromUvl = false;

	private final TransformationModel.Language<?> language;

	private final UVLDeserializer uvlDeserializer = new UVLDeserializer();

	public <T> BootstrappedTransformCommand(IDeserializer<T> bDeserializer, ISerializer<T> bSerializer,
			IModelTransformer<T> bTransformer) {
		this.language = new TransformationModel.Language<>(bDeserializer, bSerializer, bTransformer);
	}

	@Override
	public Integer call() throws Exception {
		// Run transformations
		LOGGER.debug("Starting transformation of variability artifacts...");
		try {
			if (Files.isRegularFile(sourcePath)) {
				return transformSingleFile(sourcePath);
			}
			return transformDirectory();
		} catch (IOException | NotSupportedVariabilityTypeException ex) {
			LOGGER.error("Error while handling files...");
			LOGGER.error(ex.toString());
			throw new TransformationException(ex);
		}
	}
	
	private Integer transformDirectory() throws IOException, NotSupportedVariabilityTypeException {
		Set<Path> files = new TreeSet<>(Comparator.comparingLong((Path p) -> {
		try {
			return Files.size(p);
		} catch (IOException e) {
			return Long.MAX_VALUE;
		}}).thenComparing(Comparator.comparing(Path::toString)));
		Files.createDirectories(targetPath);
		IDeserializer<?> deserializer = fromUvl ? uvlDeserializer : language.deserializer();
		LOGGER.debug(String.format("Collect files of type %s...", toStringList(deserializer.fileExtensions())));
		for (String extension : deserializer.fileExtensions()) {
			Set<Path> filesFound = TraVarTFileUtils.getPathSet(sourcePath, extension);
			files.addAll(filesFound);
			LOGGER.debug(String.format("%d files with extension %s found...", filesFound.size(), extension));
		}
		LOGGER.debug(String.format("%d files to transform...", files.size()));
		for (Path file : files) {
			int result = transformSingleFile(file);
			if (result != 0) {
				LOGGER.error(String.format("Error during transformation of file %s...", file.getFileName()));
				return result;
			}
		}
		return 0;
	}

	private Integer transformSingleFile(final Path file) throws IOException, NotSupportedVariabilityTypeException {
		TransformationModel model = fromUvl
				? new TransformationModel.UvlModel(uvlDeserializer.deserializeFromFile(file))
				: language.read(file);
		TransformationModel result = model.transform(language, file.getFileName().toString(), STRATEGY.ONE_WAY, false);
		Path resultFile = Files.isDirectory(targetPath)
				? targetPath.resolve(file.getFileName() + result.fileExtension())
				: targetPath;
		result.write(resultFile);
		return 0;
	}

}
