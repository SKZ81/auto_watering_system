package com.skz81.simplenfc2http;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;

public class AlertDialogHelper {
    public interface OnOkListener {
        public void call(DialogInterface dialog, int id);
    }


    public static AlertDialog.Builder createAlertBuilder(
                                            Context context,
                                            String title, String message,
                                            boolean cancelButton,
                                            View view,
                                            OnOkListener listener) {
        AlertDialog.Builder alertDialogBuilder = new AlertDialog.Builder(context);

        alertDialogBuilder.setTitle(title)
        .setMessage(message)
        .setPositiveButton("OK", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int id) {
                listener.call(dialog, id);
            }
        });
        if (cancelButton) {
            alertDialogBuilder.setCancelable(true)
            .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface dialog, int id) {
                    dialog.dismiss();
                }
            });
        }

        if (view != null) {
            alertDialogBuilder.setView(view);
        }

        // create alert dialog
        return alertDialogBuilder;
    }
}
