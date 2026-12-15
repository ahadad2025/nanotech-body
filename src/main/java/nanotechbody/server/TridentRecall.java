package nanotechbody.server;

/** A thrown trident that can be called back at once (see mixin.ThrownTridentCopyMixin, HandUseServer.recall). */
public interface TridentRecall {
	/** It turns round now and comes back to its owner, as a Loyalty trident does once it has hit something. */
	void nanotech$recall();
}
