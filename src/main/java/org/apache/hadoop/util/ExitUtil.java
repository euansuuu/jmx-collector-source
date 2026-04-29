// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.util;

import org.apache.commons.logging.LogFactory;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Unstable
public final class ExitUtil
{
    private static final Log LOG;
    private static volatile boolean systemExitDisabled;
    private static volatile boolean systemHaltDisabled;
    private static volatile ExitException firstExitException;
    private static volatile HaltException firstHaltException;
    
    public static void disableSystemExit() {
        ExitUtil.systemExitDisabled = true;
    }
    
    public static void disableSystemHalt() {
        ExitUtil.systemHaltDisabled = true;
    }
    
    public static boolean terminateCalled() {
        return ExitUtil.firstExitException != null;
    }
    
    public static boolean haltCalled() {
        return ExitUtil.firstHaltException != null;
    }
    
    public static ExitException getFirstExitException() {
        return ExitUtil.firstExitException;
    }
    
    public static HaltException getFirstHaltException() {
        return ExitUtil.firstHaltException;
    }
    
    public static void resetFirstExitException() {
        ExitUtil.firstExitException = null;
    }
    
    public static void resetFirstHaltException() {
        ExitUtil.firstHaltException = null;
    }
    
    public static void terminate(final int status, final String msg) throws ExitException {
        ExitUtil.LOG.info("Exiting with status " + status);
        if (ExitUtil.systemExitDisabled) {
            final ExitException ee = new ExitException(status, msg);
            ExitUtil.LOG.fatal("Terminate called", ee);
            if (null == ExitUtil.firstExitException) {
                ExitUtil.firstExitException = ee;
            }
            throw ee;
        }
        System.exit(status);
    }
    
    public static void halt(final int status, final String msg) throws HaltException {
        ExitUtil.LOG.info("Halt with status " + status + " Message: " + msg);
        if (ExitUtil.systemHaltDisabled) {
            final HaltException ee = new HaltException(status, msg);
            ExitUtil.LOG.fatal("Halt called", ee);
            if (null == ExitUtil.firstHaltException) {
                ExitUtil.firstHaltException = ee;
            }
            throw ee;
        }
        Runtime.getRuntime().halt(status);
    }
    
    public static void terminate(final int status, final Throwable t) throws ExitException {
        terminate(status, StringUtils.stringifyException(t));
    }
    
    public static void halt(final int status, final Throwable t) throws HaltException {
        halt(status, StringUtils.stringifyException(t));
    }
    
    public static void terminate(final int status) throws ExitException {
        terminate(status, "ExitException");
    }
    
    public static void halt(final int status) throws HaltException {
        halt(status, "HaltException");
    }
    
    static {
        LOG = LogFactory.getLog(ExitUtil.class.getName());
        ExitUtil.systemExitDisabled = false;
        ExitUtil.systemHaltDisabled = false;
    }
    
    public static class ExitException extends RuntimeException
    {
        private static final long serialVersionUID = 1L;
        public final int status;
        
        public ExitException(final int status, final String msg) {
            super(msg);
            this.status = status;
        }
    }
    
    public static class HaltException extends RuntimeException
    {
        private static final long serialVersionUID = 1L;
        public final int status;
        
        public HaltException(final int status, final String msg) {
            super(msg);
            this.status = status;
        }
    }
}
