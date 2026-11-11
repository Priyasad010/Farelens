package com.rideprofitanalyzer.data.model

/** How a ride came to be marked as "accepted" (a ride the driver actually took). */
enum class AcceptSource {
    /** The driver marked it in the app. */
    MANUAL,

    /** The app inferred it, e.g. from PickMe's "Today's earnings" going up. */
    AUTO,
}
