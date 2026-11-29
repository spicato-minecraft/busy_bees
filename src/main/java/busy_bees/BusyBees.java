package busy_bees;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BusyBees implements ModInitializer {
	public static final String MOD_ID = "busy_bees";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		BusyBeesConfig.load();
	}
}
