// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.crypto.key;

import java.security.InvalidParameterException;
import java.security.NoSuchAlgorithmException;
import java.util.Iterator;
import java.util.List;
import org.apache.hadoop.conf.Configuration;
import java.io.IOException;
import java.util.Map;
import org.apache.hadoop.util.ToolRunner;
import java.util.HashMap;
import java.io.PrintStream;
import org.apache.hadoop.util.Tool;
import org.apache.hadoop.conf.Configured;

public class KeyShell extends Configured implements Tool
{
    private static final String USAGE_PREFIX = "Usage: hadoop key [generic options]\n";
    private static final String COMMANDS = "   [-help]\n   [create <keyname> [-cipher <cipher>] [-size <size>]\n                     [-description <description>]\n                     [-attr <attribute=value>]\n                     [-provider <provider>] [-help]]\n   [roll <keyname> [-provider <provider>] [-help]]\n   [delete <keyname> [-provider <provider>] [-f] [-help]]\n   [list [-provider <provider>] [-metadata] [-help]]\n";
    private static final String LIST_METADATA = "keyShell.list.metadata";
    private boolean interactive;
    private Command command;
    public PrintStream out;
    public PrintStream err;
    private boolean userSuppliedProvider;
    
    public KeyShell() {
        this.interactive = true;
        this.command = null;
        this.out = System.out;
        this.err = System.err;
        this.userSuppliedProvider = false;
    }
    
    @Override
    public int run(final String[] args) throws Exception {
        int exitCode = 0;
        try {
            exitCode = this.init(args);
            if (exitCode != 0) {
                return exitCode;
            }
            if (this.command.validate()) {
                this.command.execute();
            }
            else {
                exitCode = 1;
            }
        }
        catch (final Exception e) {
            e.printStackTrace(this.err);
            return 1;
        }
        return exitCode;
    }
    
    private int init(final String[] args) throws IOException {
        final KeyProvider.Options options = KeyProvider.options(this.getConf());
        final Map<String, String> attributes = new HashMap<String, String>();
        for (int i = 0; i < args.length; ++i) {
            final boolean moreTokens = i < args.length - 1;
            if (args[i].equals("create")) {
                String keyName = "-help";
                if (moreTokens) {
                    keyName = args[++i];
                }
                this.command = new CreateCommand(keyName, options);
                if ("-help".equals(keyName)) {
                    this.printKeyShellUsage();
                    return 1;
                }
            }
            else if (args[i].equals("delete")) {
                String keyName = "-help";
                if (moreTokens) {
                    keyName = args[++i];
                }
                this.command = new DeleteCommand(keyName);
                if ("-help".equals(keyName)) {
                    this.printKeyShellUsage();
                    return 1;
                }
            }
            else if (args[i].equals("roll")) {
                String keyName = "-help";
                if (moreTokens) {
                    keyName = args[++i];
                }
                this.command = new RollCommand(keyName);
                if ("-help".equals(keyName)) {
                    this.printKeyShellUsage();
                    return 1;
                }
            }
            else if ("list".equals(args[i])) {
                this.command = new ListCommand();
            }
            else if ("-size".equals(args[i]) && moreTokens) {
                options.setBitLength(Integer.parseInt(args[++i]));
            }
            else if ("-cipher".equals(args[i]) && moreTokens) {
                options.setCipher(args[++i]);
            }
            else if ("-description".equals(args[i]) && moreTokens) {
                options.setDescription(args[++i]);
            }
            else if ("-attr".equals(args[i]) && moreTokens) {
                final String[] attrval = args[++i].split("=", 2);
                final String attr = attrval[0].trim();
                final String val = attrval[1].trim();
                if (attr.isEmpty() || val.isEmpty()) {
                    this.out.println("\nAttributes must be in attribute=value form, or quoted\nlike \"attribute = value\"\n");
                    this.printKeyShellUsage();
                    return 1;
                }
                if (attributes.containsKey(attr)) {
                    this.out.println("\nEach attribute must correspond to only one value:\natttribute \"" + attr + "\" was repeated\n");
                    this.printKeyShellUsage();
                    return 1;
                }
                attributes.put(attr, val);
            }
            else if ("-provider".equals(args[i]) && moreTokens) {
                this.userSuppliedProvider = true;
                this.getConf().set("hadoop.security.key.provider.path", args[++i]);
            }
            else if ("-metadata".equals(args[i])) {
                this.getConf().setBoolean("keyShell.list.metadata", true);
            }
            else if ("-f".equals(args[i]) || "-force".equals(args[i])) {
                this.interactive = false;
            }
            else {
                if ("-help".equals(args[i])) {
                    this.printKeyShellUsage();
                    return 1;
                }
                this.printKeyShellUsage();
                ToolRunner.printGenericCommandUsage(System.err);
                return 1;
            }
        }
        if (this.command == null) {
            this.printKeyShellUsage();
            return 1;
        }
        if (!attributes.isEmpty()) {
            options.setAttributes(attributes);
        }
        return 0;
    }
    
    private void printKeyShellUsage() {
        this.out.println("Usage: hadoop key [generic options]\n   [-help]\n   [create <keyname> [-cipher <cipher>] [-size <size>]\n                     [-description <description>]\n                     [-attr <attribute=value>]\n                     [-provider <provider>] [-help]]\n   [roll <keyname> [-provider <provider>] [-help]]\n   [delete <keyname> [-provider <provider>] [-f] [-help]]\n   [list [-provider <provider>] [-metadata] [-help]]\n");
        if (this.command != null) {
            this.out.println(this.command.getUsage());
        }
        else {
            this.out.println("===============================================================");
            this.out.println("create <keyname> [-cipher <cipher>] [-size <size>]\n                     [-description <description>]\n                     [-attr <attribute=value>]\n                     [-provider <provider>] [-help]:\n\nThe create subcommand creates a new key for the name specified\nby the <keyname> argument within the provider specified by the\n-provider argument. You may specify a cipher with the -cipher\nargument. The default cipher is currently \"AES/CTR/NoPadding\".\nThe default keysize is 128. You may specify the requested key\nlength using the -size argument. Arbitrary attribute=value\nstyle attributes may be specified using the -attr argument.\n-attr may be specified multiple times, once per attribute.\n");
            this.out.println("===============================================================");
            this.out.println("roll <keyname> [-provider <provider>] [-help]:\n\nThe roll subcommand creates a new version for the specified key\nwithin the provider indicated using the -provider argument\n");
            this.out.println("===============================================================");
            this.out.println("delete <keyname> [-provider <provider>] [-f] [-help]:\n\nThe delete subcommand deletes all versions of the key\nspecified by the <keyname> argument from within the\nprovider specified by -provider. The command asks for\nuser confirmation unless -f is specified.");
            this.out.println("===============================================================");
            this.out.println("list [-provider <provider>] [-metadata] [-help]:\n\nThe list subcommand displays the keynames contained within\na particular provider as configured in core-site.xml or\nspecified with the -provider argument. -metadata displays\nthe metadata.");
        }
    }
    
    public static void main(final String[] args) throws Exception {
        final int res = ToolRunner.run(new Configuration(), new KeyShell(), args);
        System.exit(res);
    }
    
    private abstract class Command
    {
        protected KeyProvider provider;
        
        private Command() {
            this.provider = null;
        }
        
        public boolean validate() {
            return true;
        }
        
        protected KeyProvider getKeyProvider() {
            KeyProvider provider = null;
            try {
                final List<KeyProvider> providers = KeyProviderFactory.getProviders(KeyShell.this.getConf());
                if (KeyShell.this.userSuppliedProvider) {
                    provider = providers.get(0);
                }
                else {
                    for (final KeyProvider p : providers) {
                        if (!p.isTransient()) {
                            provider = p;
                            break;
                        }
                    }
                }
            }
            catch (final IOException e) {
                e.printStackTrace(KeyShell.this.err);
            }
            return provider;
        }
        
        protected void printProviderWritten() {
            KeyShell.this.out.println(this.provider + " has been updated.");
        }
        
        protected void warnIfTransientProvider() {
            if (this.provider.isTransient()) {
                KeyShell.this.out.println("WARNING: you are modifying a transient provider.");
            }
        }
        
        public abstract void execute() throws Exception;
        
        public abstract String getUsage();
    }
    
    private class ListCommand extends Command
    {
        public static final String USAGE = "list [-provider <provider>] [-metadata] [-help]";
        public static final String DESC = "The list subcommand displays the keynames contained within\na particular provider as configured in core-site.xml or\nspecified with the -provider argument. -metadata displays\nthe metadata.";
        private boolean metadata;
        
        private ListCommand() {
            this.metadata = false;
        }
        
        @Override
        public boolean validate() {
            boolean rc = true;
            this.provider = this.getKeyProvider();
            if (this.provider == null) {
                KeyShell.this.out.println("There are no non-transient KeyProviders configured.\nUse the -provider option to specify a provider. If you\nwant to list a transient provider then you must use the\n-provider argument.");
                rc = false;
            }
            this.metadata = KeyShell.this.getConf().getBoolean("keyShell.list.metadata", false);
            return rc;
        }
        
        @Override
        public void execute() throws IOException {
            try {
                final List<String> keys = this.provider.getKeys();
                KeyShell.this.out.println("Listing keys for KeyProvider: " + this.provider);
                if (this.metadata) {
                    final KeyProvider.Metadata[] meta = this.provider.getKeysMetadata((String[])keys.toArray(new String[keys.size()]));
                    for (int i = 0; i < meta.length; ++i) {
                        KeyShell.this.out.println(keys.get(i) + " : " + meta[i]);
                    }
                }
                else {
                    for (final String keyName : keys) {
                        KeyShell.this.out.println(keyName);
                    }
                }
            }
            catch (final IOException e) {
                KeyShell.this.out.println("Cannot list keys for KeyProvider: " + this.provider + ": " + e.toString());
                throw e;
            }
        }
        
        @Override
        public String getUsage() {
            return "list [-provider <provider>] [-metadata] [-help]:\n\nThe list subcommand displays the keynames contained within\na particular provider as configured in core-site.xml or\nspecified with the -provider argument. -metadata displays\nthe metadata.";
        }
    }
    
    private class RollCommand extends Command
    {
        public static final String USAGE = "roll <keyname> [-provider <provider>] [-help]";
        public static final String DESC = "The roll subcommand creates a new version for the specified key\nwithin the provider indicated using the -provider argument\n";
        String keyName;
        
        public RollCommand(final String keyName) {
            this.keyName = null;
            this.keyName = keyName;
        }
        
        @Override
        public boolean validate() {
            boolean rc = true;
            this.provider = this.getKeyProvider();
            if (this.provider == null) {
                KeyShell.this.out.println("There are no valid KeyProviders configured. The key\nhas not been rolled. Use the -provider option to specify\na provider.");
                rc = false;
            }
            if (this.keyName == null) {
                KeyShell.this.out.println("Please provide a <keyname>.\nSee the usage description by using -help.");
                rc = false;
            }
            return rc;
        }
        
        @Override
        public void execute() throws NoSuchAlgorithmException, IOException {
            try {
                this.warnIfTransientProvider();
                KeyShell.this.out.println("Rolling key version from KeyProvider: " + this.provider + "\n  for key name: " + this.keyName);
                try {
                    this.provider.rollNewVersion(this.keyName);
                    this.provider.flush();
                    KeyShell.this.out.println(this.keyName + " has been successfully rolled.");
                    this.printProviderWritten();
                }
                catch (final NoSuchAlgorithmException e) {
                    KeyShell.this.out.println("Cannot roll key: " + this.keyName + " within KeyProvider: " + this.provider + ". " + e.toString());
                    throw e;
                }
            }
            catch (final IOException e2) {
                KeyShell.this.out.println("Cannot roll key: " + this.keyName + " within KeyProvider: " + this.provider + ". " + e2.toString());
                throw e2;
            }
        }
        
        @Override
        public String getUsage() {
            return "roll <keyname> [-provider <provider>] [-help]:\n\nThe roll subcommand creates a new version for the specified key\nwithin the provider indicated using the -provider argument\n";
        }
    }
    
    private class DeleteCommand extends Command
    {
        public static final String USAGE = "delete <keyname> [-provider <provider>] [-f] [-help]";
        public static final String DESC = "The delete subcommand deletes all versions of the key\nspecified by the <keyname> argument from within the\nprovider specified by -provider. The command asks for\nuser confirmation unless -f is specified.";
        String keyName;
        boolean cont;
        
        public DeleteCommand(final String keyName) {
            this.keyName = null;
            this.cont = true;
            this.keyName = keyName;
        }
        
        @Override
        public boolean validate() {
            this.provider = this.getKeyProvider();
            if (this.provider == null) {
                KeyShell.this.out.println("There are no valid KeyProviders configured. Nothing\nwas deleted. Use the -provider option to specify a provider.");
                return false;
            }
            if (this.keyName == null) {
                KeyShell.this.out.println("There is no keyName specified. Please specify a <keyname>. See the usage description with -help.");
                return false;
            }
            if (KeyShell.this.interactive) {
                try {
                    if (!(this.cont = ToolRunner.confirmPrompt("You are about to DELETE all versions of  key " + this.keyName + " from KeyProvider " + this.provider + ". Continue? "))) {
                        KeyShell.this.out.println(this.keyName + " has not been deleted.");
                    }
                    return this.cont;
                }
                catch (final IOException e) {
                    KeyShell.this.out.println(this.keyName + " will not be deleted.");
                    e.printStackTrace(KeyShell.this.err);
                }
            }
            return true;
        }
        
        @Override
        public void execute() throws IOException {
            this.warnIfTransientProvider();
            KeyShell.this.out.println("Deleting key: " + this.keyName + " from KeyProvider: " + this.provider);
            if (this.cont) {
                try {
                    this.provider.deleteKey(this.keyName);
                    this.provider.flush();
                    KeyShell.this.out.println(this.keyName + " has been successfully deleted.");
                    this.printProviderWritten();
                }
                catch (final IOException e) {
                    KeyShell.this.out.println(this.keyName + " has not been deleted. " + e.toString());
                    throw e;
                }
            }
        }
        
        @Override
        public String getUsage() {
            return "delete <keyname> [-provider <provider>] [-f] [-help]:\n\nThe delete subcommand deletes all versions of the key\nspecified by the <keyname> argument from within the\nprovider specified by -provider. The command asks for\nuser confirmation unless -f is specified.";
        }
    }
    
    private class CreateCommand extends Command
    {
        public static final String USAGE = "create <keyname> [-cipher <cipher>] [-size <size>]\n                     [-description <description>]\n                     [-attr <attribute=value>]\n                     [-provider <provider>] [-help]";
        public static final String DESC = "The create subcommand creates a new key for the name specified\nby the <keyname> argument within the provider specified by the\n-provider argument. You may specify a cipher with the -cipher\nargument. The default cipher is currently \"AES/CTR/NoPadding\".\nThe default keysize is 128. You may specify the requested key\nlength using the -size argument. Arbitrary attribute=value\nstyle attributes may be specified using the -attr argument.\n-attr may be specified multiple times, once per attribute.\n";
        final String keyName;
        final KeyProvider.Options options;
        
        public CreateCommand(final String keyName, final KeyProvider.Options options) {
            this.keyName = keyName;
            this.options = options;
        }
        
        @Override
        public boolean validate() {
            boolean rc = true;
            this.provider = this.getKeyProvider();
            if (this.provider == null) {
                KeyShell.this.out.println("There are no valid KeyProviders configured. No key\n was created. You can use the -provider option to specify\n a provider to use.");
                rc = false;
            }
            if (this.keyName == null) {
                KeyShell.this.out.println("Please provide a <keyname>. See the usage description with -help.");
                rc = false;
            }
            return rc;
        }
        
        @Override
        public void execute() throws IOException, NoSuchAlgorithmException {
            this.warnIfTransientProvider();
            try {
                this.provider.createKey(this.keyName, this.options);
                this.provider.flush();
                KeyShell.this.out.println(this.keyName + " has been successfully created with options " + this.options.toString() + ".");
                this.printProviderWritten();
            }
            catch (final InvalidParameterException e) {
                KeyShell.this.out.println(this.keyName + " has not been created. " + e.toString());
                throw e;
            }
            catch (final IOException e2) {
                KeyShell.this.out.println(this.keyName + " has not been created. " + e2.toString());
                throw e2;
            }
            catch (final NoSuchAlgorithmException e3) {
                KeyShell.this.out.println(this.keyName + " has not been created. " + e3.toString());
                throw e3;
            }
        }
        
        @Override
        public String getUsage() {
            return "create <keyname> [-cipher <cipher>] [-size <size>]\n                     [-description <description>]\n                     [-attr <attribute=value>]\n                     [-provider <provider>] [-help]:\n\nThe create subcommand creates a new key for the name specified\nby the <keyname> argument within the provider specified by the\n-provider argument. You may specify a cipher with the -cipher\nargument. The default cipher is currently \"AES/CTR/NoPadding\".\nThe default keysize is 128. You may specify the requested key\nlength using the -size argument. Arbitrary attribute=value\nstyle attributes may be specified using the -attr argument.\n-attr may be specified multiple times, once per attribute.\n";
        }
    }
}
