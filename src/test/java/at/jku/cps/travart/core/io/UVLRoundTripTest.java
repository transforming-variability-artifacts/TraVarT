package at.jku.cps.travart.core.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import de.vill.model.FeatureModel;

/** Fails if the UVL parser and the UVL model library do not fit together. */
class UVLRoundTripTest {

	private static final String MODEL = """
			features
			    Car {abstract}
			        mandatory
			            Engine
			                or
			                    Electric
			                    Combustion
			        optional
			            "Tow bar" {weight 12}
			            Radio
			constraints
			    Electric | Combustion | "Tow bar"
			    "Tow bar" => !Electric
			""";

	@Test
	void readingWrittenModelGivesSameModel() throws Exception {
		final UVLDeserializer reader = new UVLDeserializer();
		final UVLSerializer writer = new UVLSerializer();
		final FeatureModel model = reader.deserialize(MODEL, UVLSerializer.UVL_FORMAT);
		assertEquals(6, model.getFeatureMap().size());
		assertEquals(2, model.getOwnConstraints().size());

		final String written = writer.serialize(model);
		final FeatureModel reread = reader.deserialize(written, UVLSerializer.UVL_FORMAT);
		assertEquals(written, writer.serialize(reread));
	}
}
