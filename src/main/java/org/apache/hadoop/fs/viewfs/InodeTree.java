// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.fs.viewfs;

import java.util.HashMap;
import java.io.FileNotFoundException;
import java.util.Iterator;
import java.util.Map;
import java.util.ArrayList;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.UnsupportedFileSystemException;
import java.net.URISyntaxException;
import java.net.URI;
import org.apache.hadoop.util.StringUtils;
import org.apache.hadoop.fs.FileAlreadyExistsException;
import java.io.IOException;
import org.apache.hadoop.security.UserGroupInformation;
import java.util.List;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.Private
@InterfaceStability.Unstable
abstract class InodeTree<T>
{
    static final Path SlashPath;
    final INodeDir<T> root;
    final String homedirPrefix;
    List<MountPoint<T>> mountPoints;
    
    static String[] breakIntoPathComponents(final String path) {
        return (String[])((path == null) ? null : path.split("/"));
    }
    
    private void createLink(final String src, final String target, final boolean isLinkMerge, final UserGroupInformation aUgi) throws URISyntaxException, IOException, FileAlreadyExistsException, UnsupportedFileSystemException {
        final Path srcPath = new Path(src);
        if (!srcPath.isAbsoluteAndSchemeAuthorityNull()) {
            throw new IOException("ViewFs:Non absolute mount name in config:" + src);
        }
        final String[] srcPaths = breakIntoPathComponents(src);
        INodeDir<T> curInode = this.root;
        int i;
        for (i = 1; i < srcPaths.length - 1; ++i) {
            final String iPath = srcPaths[i];
            INode<T> nextInode = curInode.resolveInternal(iPath);
            if (nextInode == null) {
                final INodeDir<T> newDir = curInode.addDir(iPath, aUgi);
                newDir.InodeDirFs = (T)this.getTargetFileSystem((INodeDir<T>)newDir);
                nextInode = newDir;
            }
            if (nextInode instanceof INodeLink) {
                throw new FileAlreadyExistsException("Path " + nextInode.fullPath + " already exists as link");
            }
            assert nextInode instanceof INodeDir;
            curInode = (INodeDir)nextInode;
        }
        final String iPath = srcPaths[i];
        if (curInode.resolveInternal(iPath) != null) {
            final StringBuilder strB = new StringBuilder(srcPaths[0]);
            for (int j = 1; j <= i; ++j) {
                strB.append('/').append(srcPaths[j]);
            }
            throw new FileAlreadyExistsException("Path " + (Object)strB + " already exists as dir; cannot create link here");
        }
        final String fullPath = curInode.fullPath + ((curInode == this.root) ? "" : "/") + iPath;
        INodeLink<T> newLink;
        if (isLinkMerge) {
            final String[] targetsList = StringUtils.getStrings(target);
            final URI[] targetsListURI = new URI[targetsList.length];
            int k = 0;
            for (final String itarget : targetsList) {
                targetsListURI[k++] = new URI(itarget);
            }
            newLink = new INodeLink<T>(fullPath, aUgi, this.getTargetFileSystem(targetsListURI), targetsListURI);
        }
        else {
            newLink = new INodeLink<T>(fullPath, aUgi, this.getTargetFileSystem(new URI(target)), new URI(target));
        }
        curInode.addLink(iPath, newLink);
        this.mountPoints.add(new MountPoint<T>(src, newLink));
    }
    
    protected abstract T getTargetFileSystem(final URI p0) throws UnsupportedFileSystemException, URISyntaxException, IOException;
    
    protected abstract T getTargetFileSystem(final INodeDir<T> p0) throws URISyntaxException;
    
    protected abstract T getTargetFileSystem(final URI[] p0) throws UnsupportedFileSystemException, URISyntaxException;
    
    protected InodeTree(final Configuration config, final String viewName) throws UnsupportedFileSystemException, URISyntaxException, FileAlreadyExistsException, IOException {
        this.mountPoints = new ArrayList<MountPoint<T>>();
        String vName = viewName;
        if (vName == null) {
            vName = "default";
        }
        this.homedirPrefix = ConfigUtil.getHomeDirValue(config, vName);
        this.root = new INodeDir<T>("/", UserGroupInformation.getCurrentUser());
        this.root.InodeDirFs = (T)this.getTargetFileSystem((INodeDir<T>)this.root);
        this.root.isRoot = true;
        final String mtPrefix = "fs.viewfs.mounttable." + vName + ".";
        final String linkPrefix = "link.";
        final String linkMergePrefix = "linkMerge.";
        boolean gotMountTableEntry = false;
        final UserGroupInformation ugi = UserGroupInformation.getCurrentUser();
        for (final Map.Entry<String, String> si : config) {
            final String key = si.getKey();
            if (key.startsWith(mtPrefix)) {
                gotMountTableEntry = true;
                boolean isMergeLink = false;
                String src = key.substring(mtPrefix.length());
                if (src.startsWith("link.")) {
                    src = src.substring("link.".length());
                }
                else if (src.startsWith("linkMerge.")) {
                    isMergeLink = true;
                    src = src.substring("linkMerge.".length());
                }
                else {
                    if (src.startsWith("homedir")) {
                        continue;
                    }
                    throw new IOException("ViewFs: Cannot initialize: Invalid entry in Mount table in config: " + src);
                }
                final String target = si.getValue();
                this.createLink(src, target, isMergeLink, ugi);
            }
        }
        if (!gotMountTableEntry) {
            throw new IOException("ViewFs: Cannot initialize: Empty Mount table in config for viewfs://" + vName + "/");
        }
    }
    
    ResolveResult<T> resolve(final String p, final boolean resolveLastComponent) throws FileNotFoundException {
        final String[] path = breakIntoPathComponents(p);
        if (path.length <= 1) {
            final ResolveResult<T> res = new ResolveResult<T>(ResultKind.isInternalDir, this.root.InodeDirFs, this.root.fullPath, InodeTree.SlashPath);
            return res;
        }
        INodeDir<T> curInode = this.root;
        int i;
        for (i = 1; i < path.length - (resolveLastComponent ? 0 : 1); ++i) {
            final INode<T> nextInode = curInode.resolveInternal(path[i]);
            if (nextInode == null) {
                final StringBuilder failedAt = new StringBuilder(path[0]);
                for (int j = 1; j <= i; ++j) {
                    failedAt.append('/').append(path[j]);
                }
                throw new FileNotFoundException(failedAt.toString());
            }
            if (nextInode instanceof INodeLink) {
                final INodeLink<T> link = (INodeLink)nextInode;
                Path remainingPath;
                if (i >= path.length - 1) {
                    remainingPath = InodeTree.SlashPath;
                }
                else {
                    final StringBuilder remainingPathStr = new StringBuilder("/" + path[i + 1]);
                    for (int k = i + 2; k < path.length; ++k) {
                        remainingPathStr.append('/').append(path[k]);
                    }
                    remainingPath = new Path(remainingPathStr.toString());
                }
                final ResolveResult<T> res2 = new ResolveResult<T>(ResultKind.isExternalDir, link.targetFileSystem, nextInode.fullPath, remainingPath);
                return res2;
            }
            if (nextInode instanceof INodeDir) {
                curInode = (INodeDir)nextInode;
            }
        }
        Path remainingPath2;
        if (resolveLastComponent) {
            remainingPath2 = InodeTree.SlashPath;
        }
        else {
            final StringBuilder remainingPathStr2 = new StringBuilder("/" + path[i]);
            for (int j = i + 1; j < path.length; ++j) {
                remainingPathStr2.append('/').append(path[j]);
            }
            remainingPath2 = new Path(remainingPathStr2.toString());
        }
        final ResolveResult<T> res3 = new ResolveResult<T>(ResultKind.isInternalDir, curInode.InodeDirFs, curInode.fullPath, remainingPath2);
        return res3;
    }
    
    List<MountPoint<T>> getMountPoints() {
        return this.mountPoints;
    }
    
    String getHomeDirPrefixValue() {
        return this.homedirPrefix;
    }
    
    static {
        SlashPath = new Path("/");
    }
    
    enum ResultKind
    {
        isInternalDir, 
        isExternalDir;
    }
    
    static class MountPoint<T>
    {
        String src;
        INodeLink<T> target;
        
        MountPoint(final String srcPath, final INodeLink<T> mountLink) {
            this.src = srcPath;
            this.target = mountLink;
        }
    }
    
    abstract static class INode<T>
    {
        final String fullPath;
        
        public INode(final String pathToNode, final UserGroupInformation aUgi) {
            this.fullPath = pathToNode;
        }
    }
    
    static class INodeDir<T> extends INode<T>
    {
        final Map<String, INode<T>> children;
        T InodeDirFs;
        boolean isRoot;
        
        INodeDir(final String pathToNode, final UserGroupInformation aUgi) {
            super(pathToNode, aUgi);
            this.children = new HashMap<String, INode<T>>();
            this.InodeDirFs = null;
            this.isRoot = false;
        }
        
        INode<T> resolve(final String pathComponent) throws FileNotFoundException {
            final INode<T> result = this.resolveInternal(pathComponent);
            if (result == null) {
                throw new FileNotFoundException();
            }
            return result;
        }
        
        INode<T> resolveInternal(final String pathComponent) {
            return this.children.get(pathComponent);
        }
        
        INodeDir<T> addDir(final String pathComponent, final UserGroupInformation aUgi) throws FileAlreadyExistsException {
            if (this.children.containsKey(pathComponent)) {
                throw new FileAlreadyExistsException();
            }
            final INodeDir<T> newDir = new INodeDir<T>(this.fullPath + (this.isRoot ? "" : "/") + pathComponent, aUgi);
            this.children.put(pathComponent, newDir);
            return newDir;
        }
        
        void addLink(final String pathComponent, final INodeLink<T> link) throws FileAlreadyExistsException {
            if (this.children.containsKey(pathComponent)) {
                throw new FileAlreadyExistsException();
            }
            this.children.put(pathComponent, link);
        }
    }
    
    static class INodeLink<T> extends INode<T>
    {
        final boolean isMergeLink;
        final URI[] targetDirLinkList;
        final T targetFileSystem;
        
        INodeLink(final String pathToNode, final UserGroupInformation aUgi, final T targetMergeFs, final URI[] aTargetDirLinkList) {
            super(pathToNode, aUgi);
            this.targetFileSystem = targetMergeFs;
            this.targetDirLinkList = aTargetDirLinkList;
            this.isMergeLink = true;
        }
        
        INodeLink(final String pathToNode, final UserGroupInformation aUgi, final T targetFs, final URI aTargetDirLink) {
            super(pathToNode, aUgi);
            this.targetFileSystem = targetFs;
            (this.targetDirLinkList = new URI[1])[0] = aTargetDirLink;
            this.isMergeLink = false;
        }
        
        Path getTargetLink() {
            final StringBuilder result = new StringBuilder(this.targetDirLinkList[0].toString());
            for (int i = 1; i < this.targetDirLinkList.length; ++i) {
                result.append(',').append(this.targetDirLinkList[i].toString());
            }
            return new Path(result.toString());
        }
    }
    
    static class ResolveResult<T>
    {
        final ResultKind kind;
        final T targetFileSystem;
        final String resolvedPath;
        final Path remainingPath;
        
        ResolveResult(final ResultKind k, final T targetFs, final String resolveP, final Path remainingP) {
            this.kind = k;
            this.targetFileSystem = targetFs;
            this.resolvedPath = resolveP;
            this.remainingPath = remainingP;
        }
        
        boolean isInternalDir() {
            return this.kind == ResultKind.isInternalDir;
        }
    }
}
