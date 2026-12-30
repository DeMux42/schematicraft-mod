package com.schematicraft.upload;

import com.schematicraft.lib.client.ClientAccount;
import com.schematicraft.lib.client.gui.Words;
import com.schematicraft.lib.core.AccountSession;
import com.schematicraft.lib.core.UploadOutcome;
import com.schematicraft.lib.core.UploadRequest;
import com.schematicraft.lib.network.SchematiCraftAPIWrapper;
import net.minecraft.client.Minecraft;

import java.util.concurrent.CompletableFuture;

public final class EditorUpload {
    private static final String MINECRAFT_VERSION = "1.21.1";
    private static final String LOADER = "neoforge";

    private EditorUpload() {}

    public static CompletableFuture<UploadOutcome> send(Parcel.Packer packer,
                                                        UploadRequest request) {
        SchematiCraftAPIWrapper api = SchematiCraftAPIWrapper.get();
        AccountSession account = ClientAccount.session();
        long session = account.generation();
        return Parcel.send(packer, api.getExecutor(), Minecraft.getInstance(),
                contents -> account.isCurrent(session)
                        ? api.sendFile(contents.build(), request.title(), request.description(),
                                MINECRAFT_VERSION, LOADER, request.bundleId(), contents.images())
                        : refused(Words.UPLOAD_FAILED));
    }

    public static CompletableFuture<UploadOutcome> refused(String reason) {
        return CompletableFuture.failedFuture(new IllegalStateException(reason));
    }
}
