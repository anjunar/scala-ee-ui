#!/usr/bin/perl
# B-UI6: writes spikes/b-ui6-baseline's FxBench.scala from javafx-bench's. The program below the marker is copied as it
# is; the header is scala-jfx's: its packages, and `Runtime.mount` for a root.
use strict;
use warnings;
use File::Path qw(make_path);

my $base = $ARGV[0] // '.';
my $from = "$base/javafx-bench/src/main/scala/com/anjunar/scalaee/ui/javafx/bench/FxBench.scala";
my $dir  = "$base/spikes/b-ui6-baseline/src/main/scala/com/anjunar/scala/jfx/bench";

open(my $in, '<', $from) or die "$from: $!";
my $text = do { local $/; <$in> };
close($in);

my $marker = "// --- the program ---\n";
my $at = index($text, $marker);
die "no marker in $from" if $at < 0;
my $program = substr($text, $at);

my $header = <<'HEADER';
package com.anjunar.scala.jfx.bench

// B-UI6's baseline: written by bench/b-ui6.pl from javafx-bench's FxBench.scala. Do not edit.

import com.anjunar.scala.jfx.core.component.Runtime
import com.anjunar.scala.jfx.control.data.TableView.{column, columnBound, tableView}
import com.anjunar.scala.jfx.control.text.Label.label
import com.anjunar.scala.jfx.core.layout.VBox

private object BenchRoots {
  def mount(): VBox = Runtime.mount(new VBox)
}

/** scala-jfx has no holders: the port's extra row has no counterpart here. */
private object BenchExtras {
  def rounds(measure: (String, Int, Int, Int => Double) => String): Seq[String] = Nil
}

HEADER

make_path($dir);
open(my $out, '>', "$dir/FxBench.scala") or die "$dir/FxBench.scala: $!";
binmode($out);
print $out $header . $program;
close($out);
print "wrote $dir/FxBench.scala\n";
