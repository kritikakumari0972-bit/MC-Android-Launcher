package net.kdt.pojavlaunch.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcAccountSpinner;

import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.authenticator.elyby.AuthlibInjectorManager;
import net.kdt.pojavlaunch.authenticator.elyby.ElyByAuthClient;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.File;
import java.util.UUID;

public class ElyByLoginFragment extends Fragment {
    public static final String TAG = "NOVACRAFT_ELYBY_LOGIN";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private EditText usernameField;
    private EditText passwordField;
    private EditText twoFactorField;
    private TextView status;
    private Button signIn;

    public ElyByLoginFragment() {
        super(R.layout.fragment_elyby_login);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        usernameField = view.findViewById(R.id.elyby_username);
        passwordField = view.findViewById(R.id.elyby_password);
        twoFactorField = view.findViewById(R.id.elyby_two_factor);
        status = view.findViewById(R.id.elyby_status);
        signIn = view.findViewById(R.id.elyby_sign_in);

        signIn.setOnClickListener(v -> signIn());
        view.findViewById(R.id.elyby_back).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), SelectAuthFragment.class, SelectAuthFragment.TAG, null));
    }

    private void signIn() {
        String username = usernameField.getText() == null ? "" : usernameField.getText().toString().trim();
        String password = passwordField.getText() == null ? "" : passwordField.getText().toString();
        String twoFactor = twoFactorField.getText() == null ? "" : twoFactorField.getText().toString().trim();
        if (username.isEmpty()) {
            usernameField.setError(getString(R.string.novacraft_elyby_username_required));
            return;
        }
        if (password.isEmpty()) {
            passwordField.setError(getString(R.string.novacraft_elyby_password_required));
            return;
        }

        signIn.setEnabled(false);
        status.setText(R.string.novacraft_elyby_signing_in);
        final android.content.Context appContext = requireContext().getApplicationContext();
        final String clientToken = UUID.randomUUID().toString();

        new Thread(() -> {
            try {
                ElyByAuthClient.LoginResult result =
                        ElyByAuthClient.authenticate(username, password, twoFactor, clientToken);

                // Ely.by uses the authlib-injector agent for Minecraft session and skin endpoints.
                AuthlibInjectorManager.ensureInstalled();

                File accountFolder = new File(Tools.DIR_ACCOUNT_NEW);
                if (!accountFolder.exists() && !accountFolder.mkdirs()) {
                    throw new java.io.IOException("Cannot create account storage.");
                }
                File target = new File(accountFolder, result.username + ".json");
                if (target.exists()) {
                    MinecraftAccount existing = MinecraftAccount.load(result.username);
                    if (existing == null || !existing.isElyBy) {
                        throw new java.io.IOException("An account with this Minecraft name already exists under another sign-in type. Rename that profile first.");
                    }
                }

                MinecraftAccount account = new MinecraftAccount();
                account.username = result.username;
                account.profileId = result.profileId;
                account.accessToken = result.accessToken;
                account.clientToken = result.clientToken;
                account.isMicrosoft = false;
                account.isElyBy = true;
                account.msaRefreshToken = "0";
                account.save();
                PojavProfile.setCurrentProfile(appContext, account.username);

                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    passwordField.setText("");
                    twoFactorField.setText("");
                    mcAccountSpinner spinner = requireActivity().findViewById(R.id.account_spinner);
                    if (spinner != null) spinner.refreshAccounts();
                    Toast.makeText(requireContext(), R.string.novacraft_elyby_signed_in, Toast.LENGTH_SHORT).show();
                    Tools.backToMainMenu(requireActivity());
                });
            } catch (Exception error) {
                String message = error.getMessage() == null ? error.toString() : error.getMessage();
                mainHandler.post(() -> {
                    if (!isAdded()) return;
                    passwordField.setText("");
                    signIn.setEnabled(true);
                    status.setText(getString(R.string.novacraft_elyby_failed, message));
                });
            }
        }, "NovaCraft-ElyBy-Authentication").start();
    }
}
