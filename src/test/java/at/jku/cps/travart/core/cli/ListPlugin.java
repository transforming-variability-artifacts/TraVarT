package at.jku.cps.travart.core.cli;

import java.util.List;
import java.util.stream.Collectors;

import org.pf4j.Extension;

import at.jku.cps.travart.core.common.Format;
import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.common.IPlugin;
import at.jku.cps.travart.core.common.ISerializer;
import at.jku.cps.travart.core.common.IStatistics;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.core.io.UVLDeserializer;
import at.jku.cps.travart.core.io.UVLSerializer;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group.GroupType;

/**
 * A small plugin for the tests. A model of its language is a list of names, one
 * per line, and every name is an optional feature. It is registered in
 * <code>META-INF/extensions.idx</code> of the test resources.
 */
@Extension
public class ListPlugin implements IPlugin<ListPlugin.Names> {

	static final String NAME = "List";

	static final String EXTENSION = ".list";

	/** The model of the language. */
	record Names(List<String> names) {
	}

	@Override
	public IModelTransformer<Names> getTransformer() {
		return new Transformer();
	}

	@Override
	public IDeserializer<Names> getDeserializer() {
		return new Deserializer();
	}

	@Override
	public ISerializer<Names> getSerializer() {
		return new Serializer();
	}

	@Override
	public IStatistics<Names> getStatistics() {
		throw new UnsupportedOperationException();
	}

	@Override
	public String getName() {
		return NAME;
	}

	@Override
	public String getAbbreviation() {
		return NAME;
	}

	@Override
	public String getVersion() {
		return "test";
	}

	@Override
	public String getId() {
		return "list-plugin";
	}

	@Override
	public Iterable<String> getSupportedFileExtensions() {
		return List.of(EXTENSION);
	}

	static class Transformer implements IModelTransformer<Names> {

		@Override
		public FeatureModel transform(Names model, String modelName, STRATEGY level, boolean intermediate)
				throws NotSupportedVariabilityTypeException {
			String features = model.names().stream().map(n -> "            " + n + "\n").collect(Collectors.joining());
			return new UVLDeserializer().deserialize("features\n    Root\n        optional\n" + features,
					UVLSerializer.UVL_FORMAT);
		}

		@Override
		public Names transform(FeatureModel model, String modelName, STRATEGY level, boolean intermediate) {
			return new Names(TraVarTUtils.getChildren(model.getRootFeature(), GroupType.OPTIONAL).stream()
					.map(Feature::getFeatureName).sorted().toList());
		}
	}

	static class Deserializer implements IDeserializer<Names> {

		@Override
		public Names deserialize(String serial, Format format) throws NotSupportedVariabilityTypeException {
			if (serial.contains("?")) {
				throw new NotSupportedVariabilityTypeException("Not a list of names");
			}
			return new Names(serial.lines().toList());
		}

		@Override
		public Iterable<Format> supportedFormats() {
			return List.of(new Format("List", EXTENSION, true, true));
		}
	}

	static class Serializer implements ISerializer<Names> {

		@Override
		public String serialize(Names model) {
			return String.join("\n", model.names()) + "\n";
		}

		@Override
		public Format getFormat() {
			return new Format("List", EXTENSION, true, true);
		}
	}
}
