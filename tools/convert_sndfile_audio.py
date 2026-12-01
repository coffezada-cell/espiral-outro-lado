#!/usr/bin/env python3
"""Convert user-supplied audio to Minecraft-compatible Ogg Vorbis with libsndfile."""

import argparse
import ctypes
from pathlib import Path


class SoundInfo(ctypes.Structure):
    _fields_ = [
        ("frames", ctypes.c_longlong),
        ("samplerate", ctypes.c_int),
        ("channels", ctypes.c_int),
        ("format", ctypes.c_int),
        ("sections", ctypes.c_int),
        ("seekable", ctypes.c_int),
    ]


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    library = ctypes.CDLL("libsndfile.so.1")
    library.sf_open.argtypes = [ctypes.c_char_p, ctypes.c_int, ctypes.POINTER(SoundInfo)]
    library.sf_open.restype = ctypes.c_void_p
    library.sf_readf_float.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_float), ctypes.c_longlong]
    library.sf_readf_float.restype = ctypes.c_longlong
    library.sf_writef_float.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_float), ctypes.c_longlong]
    library.sf_writef_float.restype = ctypes.c_longlong
    library.sf_close.argtypes = [ctypes.c_void_p]
    library.sf_strerror.argtypes = [ctypes.c_void_p]
    library.sf_strerror.restype = ctypes.c_char_p

    source_info = SoundInfo()
    source = library.sf_open(bytes(args.source), 0x10, ctypes.byref(source_info))
    if not source:
        raise RuntimeError(library.sf_strerror(None).decode())
    output_info = SoundInfo()
    output_info.samplerate = source_info.samplerate
    output_info.channels = source_info.channels
    output_info.format = 0x200000 | 0x0060  # SF_FORMAT_OGG | SF_FORMAT_VORBIS
    args.output.parent.mkdir(parents=True, exist_ok=True)
    output = library.sf_open(bytes(args.output), 0x20, ctypes.byref(output_info))
    if not output:
        library.sf_close(source)
        raise RuntimeError(library.sf_strerror(None).decode())
    try:
        frames_per_buffer = 4096
        buffer = (ctypes.c_float * (frames_per_buffer * source_info.channels))()
        total = 0
        while True:
            frames = library.sf_readf_float(source, buffer, frames_per_buffer)
            if frames <= 0:
                break
            written = library.sf_writef_float(output, buffer, frames)
            if written != frames:
                raise RuntimeError(library.sf_strerror(output).decode())
            total += written
        print(f"{args.output}: {total / source_info.samplerate:.2f}s, "
              f"{source_info.channels} channel(s), {source_info.samplerate} Hz")
    finally:
        library.sf_close(output)
        library.sf_close(source)


if __name__ == "__main__":
    main()
