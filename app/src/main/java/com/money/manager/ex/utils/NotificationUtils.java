/*
 * Copyright (C) 2012-2018 The Android Money Manager Ex Project Team
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 3
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.money.manager.ex.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.Color;

/**
 * Assisting the creation of notifications on and after Android 8.
 */

public class NotificationUtils {

    public static final String CHANNEL_ID_RECURRING = "notification_channel_recurring";
    public static final String CHANNEL_ID_REMOTEFILE = "notification_channel_remotefile";
    public static final String CHANNEL_ID_DOWNLOADING = "notification_channel_fileoperation_downloadin";
    public static final String CHANNEL_ID_UPLOADING = "notification_channel_fileoperation_uploadin";
    public static final String CHANNEL_ID_UPLOAD_COMPLETE = "notification_channel_fileoperation_complete";
    public static final String CHANNEL_ID_CONFLICT = "notification_channel_fileoperation_conflict";
    public static final String CHANNEL_ID_SYNC_IN_PROCESS = "notification_channel_syncing";

    public static void createNotificationChannel(Context context, String channelId) {

//            CharSequence channelName = NOTIFICATION_CHANNEL_NAME;
        //int importance = NotificationManager.IMPORTANCE_LOW;
        int importance = NotificationManager.IMPORTANCE_DEFAULT;
        if (channelId.equals(CHANNEL_ID_SYNC_IN_PROCESS)) {
            importance = NotificationManager.IMPORTANCE_LOW ; // avoid vibrate or beep
        }

        // Replace channelName with channelId or similar to resolve issue #1244
        // add language support
        // String channelName = context.getString(R.string.app_name);
        // Retrive dynamic cluster for notification
        String channelName;
        String channelDesc;

        int nameResId = context.getResources().getIdentifier(channelId, "string", context.getPackageName());
        if (nameResId != 0) {
            channelName = context.getString(nameResId);
        } else {
            channelName = channelId;
        }

        int descResId = context.getResources().getIdentifier(channelId + "__description", "string", context.getPackageName());
        if (descResId != 0) {
            channelDesc = context.getString(descResId);
        } else {
            channelDesc = channelName;
        }

        NotificationChannel channel = new NotificationChannel(
                channelId, channelName, importance);

        //  Set notification description based on channel & language
        // channel.setDescription(NOTIFICATION_CHANNEL_NAME);
        channel.setDescription(channelDesc);

        //channel.setSound();

        if (importance != NotificationManager.IMPORTANCE_LOW) {
            channel.enableLights(true);
            channel.setLightColor(Color.RED);
            channel.enableVibration(true);
            channel.setVibrationPattern(new long[]{100, 200, 300, 400, 500, 400, 300, 200, 400});
        }
        //return channel;

        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if ( notificationManager != null )
            notificationManager.createNotificationChannel(channel);
    }
}
