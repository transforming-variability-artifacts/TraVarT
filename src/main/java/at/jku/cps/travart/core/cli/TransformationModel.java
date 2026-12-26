package at.jku.cps.travart.core.cli;

import java.io.IOException;
import java.nio.file.Path;

import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import at.jku.cps.travart.core.common.ISerializer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.io.UVLSerializer;
import de.vill.model.FeatureModel;

/**
 * A model during a transformation, together with its language. The model is
 * always transformed and written by its own language, so the compiler can check
 * that the types fit.
 */
sealed interface TransformationModel {

	/**
	 * Transforms a UVL model to the given language, or a model of the given
	 * language to UVL.
	 */
	TransformationModel transform(Language<?> language, String modelName, STRATEGY strategy, boolean intermediate)
			throws NotSupportedVariabilityTypeException;

	/** Returns the extension of a file in the language of this model. */
	String fileExtension();

	/** Writes this model in its language. */
	Path write(Path file) throws IOException, NotSupportedVariabilityTypeException;

	/**
	 * The language of a plugin. The same transformer is used for all files.
	 *
	 * @param <T> the type of the models
	 */
	record Language<T>(IDeserializer<T> deserializer, ISerializer<T> serializer, IModelTransformer<T> transformer) {

		static <T> Language<T> of(IPlugin<T> plugin) {
			return new Language<>(plugin.getDeserializer(), plugin.getSerializer(), plugin.getTransformer());
		}

		TransformationModel read(Path file) throws IOException, NotSupportedVariabilityTypeException {
			return new PluginModel<>(this, deserializer.deserializeFromFile(file));
		}

		private TransformationModel fromUvl(FeatureModel model, String modelName, STRATEGY strategy,
				boolean intermediate) throws NotSupportedVariabilityTypeException {
			return new PluginModel<>(this, transformer.transform(model, modelName, strategy, intermediate));
		}
	}

	/** A UVL model. */
	record UvlModel(FeatureModel model) implements TransformationModel {

		@Override
		public TransformationModel transform(Language<?> language, String modelName, STRATEGY strategy,
				boolean intermediate) throws NotSupportedVariabilityTypeException {
			return language.fromUvl(model, modelName, strategy, intermediate);
		}

		@Override
		public String fileExtension() {
			return new UVLSerializer().getFileExtension();
		}

		@Override
		public Path write(Path file) throws IOException, NotSupportedVariabilityTypeException {
			return new UVLSerializer().serializeToFile(model, file);
		}
	}

	/** A model in the language of a plugin. */
	record PluginModel<T>(Language<T> language, T model) implements TransformationModel {

		@Override
		public TransformationModel transform(Language<?> target, String modelName, STRATEGY strategy,
				boolean intermediate) throws NotSupportedVariabilityTypeException {
			if (target != language) {
				throw new IllegalArgumentException("A model has to be transformed to UVL by its own language");
			}
			return new UvlModel(language.transformer().transform(model, modelName, strategy, intermediate));
		}

		@Override
		public String fileExtension() {
			return language.serializer().getFileExtension();
		}

		@Override
		public Path write(Path file) throws IOException, NotSupportedVariabilityTypeException {
			return language.serializer().serializeToFile(model, file);
		}
	}
}
