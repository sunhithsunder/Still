package in.stillhome.launcher;

import android.service.notification.NotificationListenerService;

/** This component allows access to MediaSessionManager after explicit Android approval.
 * Still never requests, processes or saves notification contents. */
public final class PlayerAccess extends NotificationListenerService {}