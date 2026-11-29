package net.kdt.pojavlaunch.fragments;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcAccountSpinner;

import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.authenticator.local.OfflineAccountFactory;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.File;
import java.util.Locale;

public class LocalLoginFragment extends Fragment {
    public static final String TAG = "LOCAL_LOGIN_FRAGMENT";

    private EditText usernameField;

    public LocalLoginFragment() {
        super(R.layout.fragment_local_login);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        usernameField = view.findViewById(R.id.login_edit_email);
        view.findViewById(R.id.login_button).setOnClickListener(v -> createAccount());
        view.findViewById(R.id.login_back_button).setOnClickListener(v ->
                Tools.backToMainMenu(requireActivity()));
    }

    private void createAccount() {
        String username = usernameField.getText() == null
                ? "" : usernameField.getText().toString().trim();
        if (!OfflineAccountFactory.isValidUsername(username)) {
            usernameField.setError(getString(R.string.novacraft_local_invalid));
            usernameField.requestFocus();
            return;
        }

        try {
            File folder = new File(Tools.DIR_ACCOUNT_NEW);
            if (!folder.exists() && !folder.mkdirs()) {
                throw new java.io.IOException("Cannot create account storage.");
            }

            // The inherited account store is username keyed. Never overwrite a different provider.
            File accountFile = new File(folder, username + ".json");
            if (accountFile.exists()) {
                MinecraftAccount existing = MinecraftAccount.load(username);
                if (existing == null || !existing.isLocal()) {
                    usernameField.setError(getString(R.string.novacraft_account_name_taken));
                    return;
                }
            }

            MinecraftAccount account = OfflineAccountFactory.create(username);
            account.save();
            PojavProfile.setCurrentProfile(requireContext(), username);

            mcAccountSpinner spinner = requireActivity().findViewById(R.id.account_spinner);
            if (spinner != null) spinner.refreshAccounts();

            Toast.makeText(requireContext(), R.string.novacraft_local_created, Toast.LENGTH_SHORT).show();
            Tools.backToMainMenu(requireActivity());
        } catch (Exception error) {
            Toast.makeText(requireContext(),
                    getString(R.string.novacraft_local_create_failed,
                            error.getMessage() == null ? error.toString() : error.getMessage()),
                    Toast.LENGTH_LONG).show();
        }
    }
}
