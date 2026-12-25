package com.buddyapps.discsim;

/** Minimal immutable 3D vector. Frame used everywhere: x downrange, y left, z up (metres). */
public final class Vec3 {
    public final double x,y,z;
    public Vec3(double x,double y,double z) { this.x=x;this.y=y;this.z=z; }
    public Vec3 add(Vec3 b) { return new Vec3(x+b.x,y+b.y,z+b.z); }
    public Vec3 sub(Vec3 b) { return new Vec3(x-b.x,y-b.y,z-b.z); }
    public Vec3 scale(double s) { return new Vec3(x*s,y*s,z*s); }
    public double dot(Vec3 b) { return x*b.x+y*b.y+z*b.z; }
    public double length() { return Math.sqrt(x*x+y*y+z*z); }
    public Vec3 normalized() { double l=length();return l>1e-12?scale(1/l):new Vec3(0,0,0); }
    public Vec3 cross(Vec3 b) { return new Vec3(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x); }
}
