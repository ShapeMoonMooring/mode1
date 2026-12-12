package dev.golfgti.client.render;

/** What a curled edge needs to know of the line it lies along. */
interface ShellEdge {
	/** How far along the line a point is, in metres or thereabouts. */
	float along(float x, float y, float z);

	/** 0 where a seam let go or a member snapped and left a short flange, 1 where sheet tore into tongues. */
	float weight(float x, float y, float z);

	/** Which way the middle of the car lies from a point. */
	void inward(float x, float y, float z, float[] into);

	/** Above this, of a number that wanders 0 to 1 along the line, the metal flares outwards instead of folding in. */
	float flare();

	/** How long the tongues are, 1 being those of a shell torn in two. */
	float scale();

	/** How far round a tongue is bent, in radians, for a number 0 to 1. */
	float bend(float chance);

	int salt();

	/** How long the tongue at a point is, where that is laid down by the shape of the opening; otherwise negative. */
	default float tongue(float x, float y, float z) {
		return -1f;
	}

	/** How many pleats the sheet is pushed up into at a point, if it is not simply curled. */
	default int folds(float x, float y, float z) {
		return 0;
	}
}
