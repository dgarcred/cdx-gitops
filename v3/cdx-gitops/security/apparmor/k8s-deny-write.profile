#include <tunables/global>

profile k8s-deny-write flags=(attach_disconnected) {
  #include <abstractions/base>
  file,
  # Deniega cualquier escritura de ficheros
  deny /** w,
}
