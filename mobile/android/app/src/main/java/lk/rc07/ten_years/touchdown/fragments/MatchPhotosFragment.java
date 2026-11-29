package lk.rc07.ten_years.touchdown.fragments;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import lk.rc07.ten_years.touchdown.R;

/**
 * "Photos" tab of the match summary. Replaces the old in-app Facebook gallery, which needed
 * Facebook login: it now opens the match's Facebook album in the Facebook app or browser.
 */
public class MatchPhotosFragment extends Fragment {

    public static final String ALBUM_ID = "album_id";
    private static final String ALBUM_URL = "https://www.facebook.com/media/set/?set=a.";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_match_photos, container, false);
        TextView message = view.findViewById(R.id.txt_photos_message);
        Button openAlbum = view.findViewById(R.id.btn_open_album);

        final String albumId = getArguments() != null ? getArguments().getString(ALBUM_ID) : null;
        if (albumId == null || albumId.trim().isEmpty()) {
            message.setText(R.string.match_photos_none);
            openAlbum.setVisibility(View.GONE);
        } else {
            openAlbum.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openAlbum(albumId.trim());
                }
            });
        }
        return view;
    }

    private void openAlbum(String albumId) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(ALBUM_URL + Uri.encode(albumId)));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(requireContext(), R.string.no_app_to_open_link, Toast.LENGTH_LONG).show();
        }
    }
}
