package com.sky.service;

import com.sky.entity.AddressBook;
import java.util.List;

public interface AddressBookService {


    List<AddressBook> list();

    void add(AddressBook addressBook);

    AddressBook getDefault();

    void update(AddressBook addressBook);

    AddressBook getById(Long id);

    void delete(Long id);

    void setDefault(AddressBook addressBook);
}
