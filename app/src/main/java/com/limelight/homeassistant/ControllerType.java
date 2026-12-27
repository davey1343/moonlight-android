package com.limelight.homeassistant;

import com.limelight.R;

/** Controller types Vibepollo can emulate. The values match the LG version and Vibepollo's own setting. */
public enum ControllerType {
    DEFAULT("default", "Default", 0),
    DS5("vhf_ds5", "DualSense", R.drawable.ha_pad_ds5),
    DS4("vhf_ds4", "DualShock 4", R.drawable.ha_pad_ds4),
    XBOX("vhf_xbox", "Xbox Series", R.drawable.ha_pad_xbox),
    XBOX_ONE("vhf_xbox_one", "Xbox One", R.drawable.ha_pad_xbox_one),
    SWITCH("vhf_switch", "Switch Pro", R.drawable.ha_pad_switch);

    public final String vibepolloValue;
    public final String label;
    public final int badge;

    ControllerType(String vibepolloValue, String label, int badge) {
        this.vibepolloValue = vibepolloValue;
        this.label = label;
        this.badge = badge;
    }

    /** Accepts Vibepollo's values (vhf_ds5) and the short ones used in vibepollo.ini (ds5) */
    static ControllerType fromValue(String value) {
        for (ControllerType type : values()) {
            if (type.vibepolloValue.equalsIgnoreCase(value) ||
                    type.vibepolloValue.equalsIgnoreCase("vhf_" + value)) {
                return type;
            }
        }
        return DEFAULT;
    }
}
