// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.security.alias;

import java.io.Console;
import java.security.NoSuchAlgorithmException;
import java.security.InvalidParameterException;
import java.util.Iterator;
import java.util.List;
import org.apache.hadoop.conf.Configuration;
import java.util.Arrays;
import java.io.IOException;
import org.apache.hadoop.util.ToolRunner;
import java.io.PrintStream;
import org.apache.hadoop.util.Tool;
import org.apache.hadoop.conf.Configured;

public class CredentialShell extends Configured implements Tool
{
    private static final String USAGE_PREFIX = "Usage: hadoop credential [generic options]\n";
    private static final String COMMANDS = "   [--help]\n   [create <alias> [-provider provider-path]]\n   [delete <alias> [-f] [-provider provider-path]]\n   [list [-provider provider-path]]\n";
    private boolean interactive;
    private Command command;
    public PrintStream out;
    public PrintStream err;
    private boolean userSuppliedProvider;
    private String value;
    private PasswordReader passwordReader;
    
    public CredentialShell() {
        this.interactive = true;
        this.command = null;
        this.out = System.out;
        this.err = System.err;
        this.userSuppliedProvider = false;
        this.value = null;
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
    
    protected int init(final String[] args) throws IOException {
        if (0 == args.length) {
            this.printCredShellUsage();
            ToolRunner.printGenericCommandUsage(System.err);
            return 1;
        }
        for (int i = 0; i < args.length; ++i) {
            if (args[i].equals("create")) {
                if (i == args.length - 1) {
                    this.printCredShellUsage();
                    return 1;
                }
                final String alias = args[++i];
                this.command = new CreateCommand(alias);
                if (alias.equals("-help")) {
                    this.printCredShellUsage();
                    return 0;
                }
            }
            else if (args[i].equals("delete")) {
                if (i == args.length - 1) {
                    this.printCredShellUsage();
                    return 1;
                }
                final String alias = args[++i];
                this.command = new DeleteCommand(alias);
                if (alias.equals("-help")) {
                    this.printCredShellUsage();
                    return 0;
                }
            }
            else if (args[i].equals("list")) {
                this.command = new ListCommand();
            }
            else if (args[i].equals("-provider")) {
                if (i == args.length - 1) {
                    this.printCredShellUsage();
                    return 1;
                }
                this.userSuppliedProvider = true;
                this.getConf().set("hadoop.security.credential.provider.path", args[++i]);
            }
            else if (args[i].equals("-f") || args[i].equals("-force")) {
                this.interactive = false;
            }
            else if (args[i].equals("-v") || args[i].equals("-value")) {
                this.value = args[++i];
            }
            else {
                if (args[i].equals("-help")) {
                    this.printCredShellUsage();
                    return 0;
                }
                this.printCredShellUsage();
                ToolRunner.printGenericCommandUsage(System.err);
                return 1;
            }
        }
        return 0;
    }
    
    private void printCredShellUsage() {
        this.out.println("Usage: hadoop credential [generic options]\n   [--help]\n   [create <alias> [-provider provider-path]]\n   [delete <alias> [-f] [-provider provider-path]]\n   [list [-provider provider-path]]\n");
        if (this.command != null) {
            this.out.println(this.command.getUsage());
        }
        else {
            this.out.println("===============================================================");
            this.out.println("create <alias> [-provider provider-path]:\n\nThe create subcommand creates a new credential for the name specified\nas the <alias> argument within the provider indicated through\nthe -provider argument.");
            this.out.println("===============================================================");
            this.out.println("delete <alias> [-f] [-provider provider-path]:\n\nThe delete subcommand deletes the credential\nspecified as the <alias> argument from within the provider\nindicated through the -provider argument. The command asks for\nconfirmation unless the -f option is specified.");
            this.out.println("===============================================================");
            this.out.println("list [-provider provider-path]:\n\nThe list subcommand displays the aliases contained within \na particular provider - as configured in core-site.xml or indicated\nthrough the -provider argument.");
        }
    }
    
    protected char[] promptForCredential() throws IOException {
        final PasswordReader c = this.getPasswordReader();
        if (c == null) {
            throw new IOException("No console available for prompting user.");
        }
        char[] cred = null;
        boolean noMatch;
        do {
            final char[] newPassword1 = c.readPassword("Enter password: ");
            final char[] newPassword2 = c.readPassword("Enter password again: ");
            noMatch = !Arrays.equals(newPassword1, newPassword2);
            if (noMatch) {
                if (newPassword1 != null) {
                    Arrays.fill(newPassword1, ' ');
                }
                c.format("Passwords don't match. Try again.%n");
            }
            else {
                cred = newPassword1;
            }
            if (newPassword2 != null) {
                Arrays.fill(newPassword2, ' ');
            }
        } while (noMatch);
        return cred;
    }
    
    public PasswordReader getPasswordReader() {
        if (this.passwordReader == null) {
            this.passwordReader = new PasswordReader();
        }
        return this.passwordReader;
    }
    
    public void setPasswordReader(final PasswordReader reader) {
        this.passwordReader = reader;
    }
    
    public static void main(final String[] args) throws Exception {
        final int res = ToolRunner.run(new Configuration(), new CredentialShell(), args);
        System.exit(res);
    }
    
    private abstract class Command
    {
        protected CredentialProvider provider;
        
        private Command() {
            this.provider = null;
        }
        
        public boolean validate() {
            return true;
        }
        
        protected CredentialProvider getCredentialProvider() {
            CredentialProvider provider = null;
            try {
                final List<CredentialProvider> providers = CredentialProviderFactory.getProviders(CredentialShell.this.getConf());
                if (CredentialShell.this.userSuppliedProvider) {
                    provider = providers.get(0);
                }
                else {
                    for (final CredentialProvider p : providers) {
                        if (!p.isTransient()) {
                            provider = p;
                            break;
                        }
                    }
                }
            }
            catch (final IOException e) {
                e.printStackTrace(CredentialShell.this.err);
            }
            return provider;
        }
        
        protected void printProviderWritten() {
            CredentialShell.this.out.println(this.provider.getClass().getName() + " has been updated.");
        }
        
        protected void warnIfTransientProvider() {
            if (this.provider.isTransient()) {
                CredentialShell.this.out.println("WARNING: you are modifying a transient provider.");
            }
        }
        
        public abstract void execute() throws Exception;
        
        public abstract String getUsage();
    }
    
    private class ListCommand extends Command
    {
        public static final String USAGE = "list [-provider provider-path]";
        public static final String DESC = "The list subcommand displays the aliases contained within \na particular provider - as configured in core-site.xml or indicated\nthrough the -provider argument.";
        
        @Override
        public boolean validate() {
            boolean rc = true;
            this.provider = this.getCredentialProvider();
            if (this.provider == null) {
                CredentialShell.this.out.println("There are no non-transient CredentialProviders configured.\nConsider using the -provider option to indicate the provider\nto use. If you want to list a transient provider then you\nyou MUST use the -provider argument.");
                rc = false;
            }
            return rc;
        }
        
        @Override
        public void execute() throws IOException {
            try {
                final List<String> aliases = this.provider.getAliases();
                CredentialShell.this.out.println("Listing aliases for CredentialProvider: " + this.provider.toString());
                for (final String alias : aliases) {
                    CredentialShell.this.out.println(alias);
                }
            }
            catch (final IOException e) {
                CredentialShell.this.out.println("Cannot list aliases for CredentialProvider: " + this.provider.toString() + ": " + e.getMessage());
                throw e;
            }
        }
        
        @Override
        public String getUsage() {
            return "list [-provider provider-path]:\n\nThe list subcommand displays the aliases contained within \na particular provider - as configured in core-site.xml or indicated\nthrough the -provider argument.";
        }
    }
    
    private class DeleteCommand extends Command
    {
        public static final String USAGE = "delete <alias> [-f] [-provider provider-path]";
        public static final String DESC = "The delete subcommand deletes the credential\nspecified as the <alias> argument from within the provider\nindicated through the -provider argument. The command asks for\nconfirmation unless the -f option is specified.";
        String alias;
        boolean cont;
        
        public DeleteCommand(final String alias) {
            this.alias = null;
            this.cont = true;
            this.alias = alias;
        }
        
        @Override
        public boolean validate() {
            this.provider = this.getCredentialProvider();
            if (this.provider == null) {
                CredentialShell.this.out.println("There are no valid CredentialProviders configured.\nNothing will be deleted.\nConsider using the -provider option to indicate the provider to use.");
                return false;
            }
            if (this.alias == null) {
                CredentialShell.this.out.println("There is no alias specified. Please provide themandatory <alias>. See the usage description with -help.");
                return false;
            }
            if (CredentialShell.this.interactive) {
                try {
                    if (!(this.cont = ToolRunner.confirmPrompt("You are about to DELETE the credential " + this.alias + " from CredentialProvider " + this.provider.toString() + ". Continue? "))) {
                        CredentialShell.this.out.println("Nothing has been be deleted.");
                    }
                    return this.cont;
                }
                catch (final IOException e) {
                    CredentialShell.this.out.println(this.alias + " will not be deleted.");
                    e.printStackTrace(CredentialShell.this.err);
                }
            }
            return true;
        }
        
        @Override
        public void execute() throws IOException {
            this.warnIfTransientProvider();
            CredentialShell.this.out.println("Deleting credential: " + this.alias + " from CredentialProvider: " + this.provider.toString());
            if (this.cont) {
                try {
                    this.provider.deleteCredentialEntry(this.alias);
                    CredentialShell.this.out.println(this.alias + " has been successfully deleted.");
                    this.provider.flush();
                    this.printProviderWritten();
                }
                catch (final IOException e) {
                    CredentialShell.this.out.println(this.alias + " has NOT been deleted.");
                    throw e;
                }
            }
        }
        
        @Override
        public String getUsage() {
            return "delete <alias> [-f] [-provider provider-path]:\n\nThe delete subcommand deletes the credential\nspecified as the <alias> argument from within the provider\nindicated through the -provider argument. The command asks for\nconfirmation unless the -f option is specified.";
        }
    }
    
    private class CreateCommand extends Command
    {
        public static final String USAGE = "create <alias> [-provider provider-path]";
        public static final String DESC = "The create subcommand creates a new credential for the name specified\nas the <alias> argument within the provider indicated through\nthe -provider argument.";
        String alias;
        
        public CreateCommand(final String alias) {
            this.alias = null;
            this.alias = alias;
        }
        
        @Override
        public boolean validate() {
            boolean rc = true;
            this.provider = this.getCredentialProvider();
            if (this.provider == null) {
                CredentialShell.this.out.println("There are no valid CredentialProviders configured.\nCredential will not be created.\nConsider using the -provider option to indicate the provider to use.");
                rc = false;
            }
            if (this.alias == null) {
                CredentialShell.this.out.println("There is no alias specified. Please provide themandatory <alias>. See the usage description with -help.");
                rc = false;
            }
            return rc;
        }
        
        @Override
        public void execute() throws IOException, NoSuchAlgorithmException {
            this.warnIfTransientProvider();
            try {
                char[] credential = null;
                if (CredentialShell.this.value != null) {
                    credential = CredentialShell.this.value.toCharArray();
                }
                else {
                    credential = CredentialShell.this.promptForCredential();
                }
                this.provider.createCredentialEntry(this.alias, credential);
                CredentialShell.this.out.println(this.alias + " has been successfully created.");
                this.provider.flush();
                this.printProviderWritten();
            }
            catch (final InvalidParameterException e) {
                CredentialShell.this.out.println(this.alias + " has NOT been created. " + e.getMessage());
                throw e;
            }
            catch (final IOException e2) {
                CredentialShell.this.out.println(this.alias + " has NOT been created. " + e2.getMessage());
                throw e2;
            }
        }
        
        @Override
        public String getUsage() {
            return "create <alias> [-provider provider-path]:\n\nThe create subcommand creates a new credential for the name specified\nas the <alias> argument within the provider indicated through\nthe -provider argument.";
        }
    }
    
    public static class PasswordReader
    {
        public char[] readPassword(final String prompt) {
            final Console console = System.console();
            final char[] pass = console.readPassword(prompt, new Object[0]);
            return pass;
        }
        
        public void format(final String message) {
            final Console console = System.console();
            console.format(message, new Object[0]);
        }
    }
}
