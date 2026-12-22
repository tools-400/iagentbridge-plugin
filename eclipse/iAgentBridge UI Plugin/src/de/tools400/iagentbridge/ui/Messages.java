/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.iagentbridge.ui;

import org.eclipse.osgi.util.NLS;

/**
 * Texts of the user interface of the UI plug-in. The texts for the agent, e.g.
 * the descriptions of the tools, are English and not translated.
 */
public class Messages extends NLS {

    private static final String BUNDLE_NAME = "de.tools400.iagentbridge.ui.messages"; //$NON-NLS-1$

    public static String Description_preference_page;
    public static String Label_Dialogs_of_the_test_instance;
    public static String Label_Dialogs_background;
    public static String Label_Dialogs_foreground;
    public static String Note_Setting_is_forwarded;
    public static String Label_Marks_of_images;
    public static String Label_Color_colon;
    public static String Label_Line_width_pixels_colon;
    public static String Label_Radius_of_the_corners_pixels_colon;
    public static String Label_Space_around_the_text_or_control_pixels_colon;
    public static String Error_Whole_number_from_A_to_B;
    public static String Label_Preview;
    public static String Label_Title_bar_of_images;
    public static String Label_Own_color_of_the_active_title_bar;
    public static String Note_Not_available_in_this_RDi;
    public static String Label_Images;
    public static String Label_Space_after_the_last_tab_pixels_colon;
    public static String Note_Space_after_the_last_tab;
    public static String Task_Starting_A;
    public static String Task_Running_Ant_target_A_of_B;
    public static String Task_Preparing_build_of_update_site_A;
    public static String Task_Building_update_site_A;

    static {
        NLS.initializeMessages(BUNDLE_NAME, Messages.class);
    }

    private Messages() {
    }
}
