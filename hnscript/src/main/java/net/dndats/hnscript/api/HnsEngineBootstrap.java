package net.dndats.hnscript.api;

/**
 * Service-provider contract implemented by host mods (such as Hackers 'n Slashers) to register
 * custom script domains, event schemas, component extractors, and built-in functions
 * as soon as the HnScript engine initializes.
 */
public interface HnsEngineBootstrap {

    /**
     * Registers host mod script extensions into HnScript registries.
     * Implementations must be idempotent.
     */
    void bootstrap();
}
